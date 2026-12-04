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
	// 인가 URL 발급 시 세션 저장, 콜백에서 1회 사용
	private static final String OAUTH_STATE = "OAUTH_STATE";
    // 미가입자의 소셜 계정 정보를 가입 요청까지 보관하는 세션 키
    private static final String PENDING_SIGNUP = "PENDING_SIGNUP";

    private final OAuthClient oauthClient;
    private final AuthAccountService authAccountService;

    public AuthService(OAuthClient oauthClient, AuthAccountService authAccountService) {
        this.oauthClient = oauthClient;
        this.authAccountService = authAccountService;
    }

    // 로그인 시도별 state를 인가 URL과 세션에 함께 저장 (콜백에서 비교)
    public String authorizeUrl(OAuthProvider provider, HttpSession session) {
        // 로그인 시도마다 새 무작위 UUID 문자열
        String state = UUID.randomUUID().toString();
        String url = oauthClient.authorizeUrl(provider, state);

        // 같은 세션의 state 검증·로그인 시도 갱신 동시 실행 방지용 잠금
        synchronized (WebUtils.getSessionMutex(session)) {
            // 새 로그인 시도 → 이전 가입 대기 정보 삭제
            session.removeAttribute(PENDING_SIGNUP);
            session.setAttribute(OAUTH_STATE, new OAuthState(provider, state));
        }
        return url;
    }

    public OAuthCallbackResponse callback(OAuthProvider provider, String code, String state,
            HttpServletRequest request) {
        // 로그인 시작 때 만든 세션이 있을 때만 제공자·state 확인
        HttpSession session = request.getSession(false);
        consumeState(session, provider, state);

        // state 검증 후 인가 코드로 제공자 프로필 조회
        OAuthProfile profile = oauthClient.fetchProfile(provider, code, state);
        Optional<UserResponse> existing = authAccountService.loginIfRegistered(provider, profile);

        if (existing.isPresent()) {
            // 기존 회원: 로그인 세션 설정 후 LOGGED_IN 응답
            UserResponse user = existing.get();
            logIn(request, session, user.id());
            return OAuthCallbackResponse.loggedIn(user);
        }

        // 미가입자: 소셜 계정 정보를 세션에 보관, 추천 무호와 SIGNUP_REQUIRED 응답
        session.setAttribute(PENDING_SIGNUP,
                new PendingSignup(provider, profile.providerUserId(), profile.email()));
        return OAuthCallbackResponse.signupRequired(profile.nickname());
    }

	public UserResponse signup(String rawNickname, HttpServletRequest request) {
		// 무호 앞뒤 공백 제거 후 코드 포인트 기준 2~12자 검사
		String nickname = rawNickname == null ? "" : rawNickname.strip();
		int length = nickname.codePointCount(0, nickname.length());
		if (length < 2 || length > 12) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}

		// 콜백에서 저장한 가입 대기 정보 확인, 없으면 가입 처음부터
		HttpSession session = request.getSession(false);
		if (session == null || !(session.getAttribute(PENDING_SIGNUP) instanceof PendingSignup pending)) {
			throw new BusinessException(ErrorCode.SIGNUP_SESSION_EXPIRED);
		}

		UserResponse user;

		try {
			user = authAccountService.register(pending.provider(), pending.providerUserId(), pending.email(), nickname);
		}
		catch (DataIntegrityViolationException ex) {
			// 원인 예외를 따라가며 위반된 제약 이름 확인
			// 제약별로 가입 대기 정보 삭제·유지 결정
			for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
				if(cause instanceof ConstraintViolationException constraint) {
					String name = constraint.getConstraintName();
					// 그 사이 같은 소셜 계정이 가입됨 → 가입 대기 정보를 지우고 로그인부터 다시
					if ("uk_social_accounts_provider_user".equals(name)) {
						session.removeAttribute(PENDING_SIGNUP);
						throw new BusinessException(ErrorCode.SOCIAL_ACCOUNT_ALREADY_LINKED);
					}
					// 무호만 겹침 → 가입 대기 정보 유지, 다른 무호로 바로 재시도 가능
					if ("uk_users_nickname_lower".equals(name)) {
						throw new BusinessException(ErrorCode.NICKNAME_TAKEN);
					}
				}
			}
			throw ex;
		}

		// 가입 완료 후 기존 회원과 같은 방식으로 로그인 세션 설정
		logIn(request, session, user.id());
		return user;
	}

	private void consumeState(HttpSession session, OAuthProvider provider, String state) {
		if (session == null) {
			throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
		}

		// state 검증·삭제를 한 잠금 안에서 처리 (중복 콜백의 state 재사용 방지)
		synchronized (WebUtils.getSessionMutex(session)) {
			// 세션의 OAuthState와 제공자·state가 모두 일치해야 콜백 허용
			if (!(session.getAttribute(OAUTH_STATE) instanceof OAuthState saved) || saved.provider() != provider
					|| !saved.state().equals(state)) {
				throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
			}
			session.removeAttribute(OAUTH_STATE);
		}
	}

	private void logIn(HttpServletRequest request, HttpSession session, UUID userId) {
        // 로그인 성공 시 세션 ID 변경 (세션 고정 공격 방지)
        request.changeSessionId();
        // 인증 필요 요청에서 쓸 사용자 ID 세션 저장
        LoginSessions.store(session, userId);
        session.removeAttribute(PENDING_SIGNUP);
    }

    // 세션은 DB(Spring Session JDBC)에 직렬화 저장 → 세션 값은 Serializable 필수
    private record OAuthState(OAuthProvider provider, String state) implements Serializable {
    }

    private record PendingSignup(OAuthProvider provider, String providerUserId, String email) implements Serializable {
    }
}
