package com.wuxiamate.auth.service;

import java.io.Serializable;
import java.util.Optional;
import java.util.UUID;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.util.WebUtils;

import com.wuxiamate.auth.dto.response.OAuthCallbackResponse;
import com.wuxiamate.auth.oauth.OAuthClient;
import com.wuxiamate.auth.oauth.OAuthProfile;
import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.global.session.LoginSessions;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.user.dto.response.UserResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Service
public class AuthService {
	// 인가 URL을 발급할 때 세션에 저장하고 콜백에서 한 번 사용한다.
	private static final String OAUTH_STATE = "OAUTH_STATE";
    // 미가입자의 소셜 계정 정보를 가입 요청까지 세션에 보관하는 키다.
    private static final String PENDING_SIGNUP = "PENDING_SIGNUP";

    private final OAuthClient oauthClient;
    private final AuthAccountService authAccountService;

    public AuthService(OAuthClient oauthClient, AuthAccountService authAccountService) {
        this.oauthClient = oauthClient;
        this.authAccountService = authAccountService;
    }

    // 이번 로그인 시도의 state를 인가 URL에 넣고, 콜백에서 비교할 수 있도록 세션에도 저장한다.
    public String authorizeUrl(OAuthProvider provider, HttpSession session) {
        // 로그인 시도마다 새 무작위 UUID를 만들고 문자열로 바꾼다.
        String state = UUID.randomUUID().toString();
        String url = oauthClient.authorizeUrl(provider, state);

        // 같은 세션에서 콜백의 state 검증과 로그인 시도 갱신이 겹치지 않도록 잠근다.
        synchronized (WebUtils.getSessionMutex(session)) {
            // 새 로그인 시도를 시작하므로 이전 가입 대기 정보를 지운다.
            session.removeAttribute(PENDING_SIGNUP);
            session.setAttribute(OAUTH_STATE, new OAuthState(provider, state));
        }
        return url;
    }

    public OAuthCallbackResponse callback(OAuthProvider provider, String code, String state,
            HttpServletRequest request) {
        // 로그인 시작 때 만든 세션이 있을 때만 가져와서 제공자와 state를 확인한다.
        HttpSession session = request.getSession(false);
        consumeState(session, provider, state);

        // state 검증이 끝나면 인가 코드로 제공자의 프로필을 가져온다.
        OAuthProfile profile = oauthClient.fetchProfile(provider, code, state);
        Optional<UserResponse> existing = authAccountService.loginIfRegistered(provider, profile);

        if (existing.isPresent()) {
            // 기존 회원의 로그인 세션을 설정하고 LOGGED_IN 응답을 만든다.
            UserResponse user = existing.get();
            logIn(request, session, user.id());
            return OAuthCallbackResponse.loggedIn(user);
        }

        // 가입 요청에서 사용할 소셜 계정 정보를 세션에 보관하고, 추천 무호와 함께 SIGNUP_REQUIRED를 반환한다.
        session.setAttribute(PENDING_SIGNUP,
                new PendingSignup(provider, profile.providerUserId(), profile.email()));
        return OAuthCallbackResponse.signupRequired(profile.nickname());
    }

	public UserResponse signup(String rawNickname, HttpServletRequest request) {
		// 무호의 앞뒤 공백을 제거하고 유니코드 코드 포인트 기준으로 2~12자인지 확인한다.
		String nickname = rawNickname == null ? "" : rawNickname.strip();
		int length = nickname.codePointCount(0, nickname.length());
		if (length < 2 || length > 12) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}

		// 콜백에서 저장한 가입 대기 정보로 제공자와 계정 ID를 확인한다. 세션이나 정보가 없으면 가입을 다시 시작해야 한다.
		HttpSession session = request.getSession(false);
		if (session == null || !(session.getAttribute(PENDING_SIGNUP) instanceof PendingSignup pending)) {
			throw new BusinessException(ErrorCode.SIGNUP_SESSION_EXPIRED);
		}

		UserResponse user;

		try {
			user = authAccountService.register(pending.provider(), pending.providerUserId(), pending.email(), nickname);
		}
		catch (DataIntegrityViolationException ex) {
			// 원인 예외를 따라가며 소셜 계정 중복 제약 위반인지 확인한다.
			// 해당 위반이면 가입 대기 정보를 지우고 이미 연결된 계정이라는 오류를 반환한다.
			for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
				if(cause instanceof ConstraintViolationException constraint) {
					String name = constraint.getConstraintName();
					// 그 사이 같은 소셜 계정이 가입됨 → 가입 대기 정보를 지우고 로그인부터 다시
					if ("uk_social_accounts_provider_user".equals(name)) {
						session.removeAttribute(PENDING_SIGNUP);
						throw new BusinessException(ErrorCode.SOCIAL_ACCOUNT_ALREADY_LINKED);
					}
					// 무호만 겹침 → 가입 대기 정보는 남겨 둬서 다른 무호로 바로 다시 시도할 수 있게
					if ("uk_users_nickname_lower".equals(name)) {
						throw new BusinessException(ErrorCode.NICKNAME_TAKEN);
					}
				}
			}
			throw ex;
		}

		// 가입이 완료되면 기존 회원과 같은 방식으로 로그인 세션을 설정한다.
		logIn(request, session, user.id());
		return user;
	}

	private void consumeState(HttpSession session, OAuthProvider provider, String state) {
		if (session == null) {
			throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
		}

		// 중복 콜백이 같은 state를 두 번 사용하지 못하도록 검증과 삭제를 하나의 잠금 안에서 처리한다.
		synchronized (WebUtils.getSessionMutex(session)) {
			// 세션에 OAuthState가 있고 제공자와 state가 모두 일치해야 콜백을 받아들인다.
			if (!(session.getAttribute(OAUTH_STATE) instanceof OAuthState saved) || saved.provider() != provider
					|| !saved.state().equals(state)) {
				throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
			}
			session.removeAttribute(OAUTH_STATE);
		}
	}

	private void logIn(HttpServletRequest request, HttpSession session, UUID userId) {
        // 세션 고정 공격을 막기 위해 로그인 성공 시 기존 세션의 ID를 바꾼다.
        request.changeSessionId();
        // 이후 인증이 필요한 요청에서 사용할 사용자 ID를 세션에 저장한다.
        LoginSessions.store(session, userId);
        session.removeAttribute(PENDING_SIGNUP);
    }

    // 세션은 DB(Spring Session JDBC)에 직렬화해서 저장하므로 세션에 넣는 값은 Serializable 이어야 해요.
    private record OAuthState(OAuthProvider provider, String state) implements Serializable {
    }

    private record PendingSignup(OAuthProvider provider, String providerUserId, String email) implements Serializable {
    }
}
