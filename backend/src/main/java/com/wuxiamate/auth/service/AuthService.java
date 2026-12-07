package com.wuxiamate.auth.service;

import java.io.Serializable;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.util.WebUtils;

import com.wuxiamate.auth.dto.request.SignupTermsRequest;
import com.wuxiamate.auth.dto.response.OAuthCallbackResponse;
import com.wuxiamate.auth.oauth.OAuthClient;
import com.wuxiamate.auth.oauth.OAuthProfile;
import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.global.session.LoginSessions;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ConstraintViolations;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.terms.TermsCatalog;
import com.wuxiamate.terms.TermsDecision;
import com.wuxiamate.user.dto.response.UserResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {
	// 인가 URL 발급 시 세션 저장, 콜백에서 1회 사용
	private static final String OAUTH_STATE = "OAUTH_STATE";
    // 미가입자의 소셜 계정 정보를 가입 요청까지 보관하는 세션 키
    private static final String PENDING_SIGNUP = "PENDING_SIGNUP";

    private final OAuthClient oauthClient;
    private final AuthAccountService authAccountService;
    private final TermsCatalog termsCatalog;
    private final AppTime appTime;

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
        // 약관 동의 전이라 terms는 null
        session.setAttribute(PENDING_SIGNUP,
                new PendingSignup(provider, profile.providerUserId(), profile.email(), null));
        return OAuthCallbackResponse.signupRequired(profile.nickname());
    }

	// 약관 동의 화면의 결정을 검사 후 가입 대기 정보에 보관 (계정은 아직 만들지 않음)
	// - 다시 보내면 마지막 결정으로 교체
	// - 동의 시각 = 이 요청을 받은 시각
	public void agreeTerms(List<SignupTermsRequest.Agreement> agreements, HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		PendingSignup pending = pendingSignup(session);

		Instant now = appTime.now();
		List<TermsDecision> decisions = agreements.stream()
				.map(agreement -> new TermsDecision(agreement.type(), agreement.version(), agreement.agreed(), now))
				.toList();
		termsCatalog.verify(decisions);

		session.setAttribute(PENDING_SIGNUP, pending.withTerms(decisions));
	}

	// nickname: 컨트롤러 @Valid에서 공백 제거·길이 검사 완료된 값
	public UserResponse signup(String nickname, HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		PendingSignup pending = pendingSignup(session);

		// 약관 동의 없이 가입 불가
		if (pending.terms() == null) {
			throw new BusinessException(ErrorCode.TERMS_AGREEMENT_REQUIRED);
		}
		// 동의 후 가입 전에 약관이 바뀐 경우 → 409, 바뀐 약관에 다시 동의
		termsCatalog.verify(pending.terms());

		UserResponse user;

		try {
			user = authAccountService.register(
					pending.provider(), pending.providerUserId(), pending.email(), nickname, pending.terms());
		}
		catch (DataIntegrityViolationException ex) {
			// 위반된 제약별로 오류 코드·가입 대기 정보 처리 결정
			switch (ConstraintViolations.nameOf(ex)) {
				// 그 사이 같은 소셜 계정이 가입됨 → 가입 대기 정보 삭제, 로그인부터 다시
				case "uk_social_accounts_provider_user" -> {
					session.removeAttribute(PENDING_SIGNUP);
					throw new BusinessException(ErrorCode.SOCIAL_ACCOUNT_ALREADY_LINKED);
				}
				// 무호만 겹침 → 가입 대기 정보 유지, 다른 무호로 바로 재시도 가능
				case "uk_users_nickname_lower" -> throw new BusinessException(ErrorCode.NICKNAME_TAKEN);
				// 예상 못 한 제약 위반·제약 이름 없음 → 그대로 던짐 (500)
				case null, default -> throw ex;
			}
		}

		// 가입 완료 후 기존 회원과 같은 방식으로 로그인 세션 설정
		logIn(request, session, user.id());
		return user;
	}

	// 콜백에서 저장한 가입 대기 정보, 없으면 가입 처음부터 (SIGNUP_SESSION_EXPIRED)
	private PendingSignup pendingSignup(HttpSession session) {
		if (session == null || !(session.getAttribute(PENDING_SIGNUP) instanceof PendingSignup pending)) {
			throw new BusinessException(ErrorCode.SIGNUP_SESSION_EXPIRED);
		}
		return pending;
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

    // terms: 약관 동의 전 null, 동의 후 항목별 결정
    private record PendingSignup(OAuthProvider provider, String providerUserId, String email,
            List<TermsDecision> terms) implements Serializable {

        PendingSignup withTerms(List<TermsDecision> decisions) {
            return new PendingSignup(provider, providerUserId, email, decisions);
        }
    }
}
