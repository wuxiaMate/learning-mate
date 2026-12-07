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
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ConstraintViolations;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.session.LoginSessions;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.terms.TermsCatalog;
import com.wuxiamate.terms.TermsDecision;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/**
 * 소셜 로그인·가입 흐름
 * - 로그인: 인가 URL 발급 → 제공자 로그인 → 콜백(state 검증, 프로필 조회) → 기존 회원이면 로그인
 * - 가입: 콜백에서 미가입 확인 → 약관 동의 → 무호 입력 → 계정 생성 후 로그인
 * - 세션 값
 *   - OAUTH_STATE: 인가 URL 발급 시 저장, 콜백에서 1회 사용 후 삭제
 *   - PENDING_SIGNUP: 미가입자의 소셜 계정 정보·약관 결정, 가입 완료 또는 새 로그인 시도 시 삭제
 */
@Service
@RequiredArgsConstructor
public class AuthService {

	private static final String OAUTH_STATE = "OAUTH_STATE";
	private static final String PENDING_SIGNUP = "PENDING_SIGNUP";

	private final OAuthClient oauthClient;
	private final UserService userService;
	private final AuthAccountService authAccountService;
	private final TermsCatalog termsCatalog;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 소셜 로그인 시작
	// ------------------------------------------------------------

	/**
	 * 제공자 인가 URL 발급
	 * 1. 로그인 시도마다 새 state(무작위 UUID) 생성
	 * 2. state를 담은 제공자 인가 URL 생성
	 * 3. 세션 잠금 안에서 이전 가입 대기 정보 삭제, 새 state 저장
	 *    - 잠금 이유: 같은 세션의 콜백 state 검증과 동시에 실행되지 않게 함
	 * 4. URL 반환 → 프론트가 브라우저를 제공자 로그인 화면으로 이동
	 */
	public String authorizeUrl(OAuthProvider provider, HttpSession session) {
		String state = UUID.randomUUID().toString();
		String url = oauthClient.authorizeUrl(provider, state);

		synchronized (WebUtils.getSessionMutex(session)) {
			session.removeAttribute(PENDING_SIGNUP);
			session.setAttribute(OAUTH_STATE, new OAuthState(provider, state));
		}
		return url;
	}

	// ------------------------------------------------------------
	// 2. 소셜 로그인 콜백
	// ------------------------------------------------------------

	/**
	 * 제공자가 돌려보낸 인가 코드 처리
	 * 1. 세션에 저장한 state와 비교 (consumeState), 다르면 400 INVALID_OAUTH_STATE
	 * 2. 인가 코드로 제공자 프로필 조회 (제공자 사용자 ID, 이메일, 이름)
	 * 3. 이미 가입한 소셜 계정이면 로그인 세션 설정 후 LOGGED_IN
	 * 4. 처음 온 사용자면 계정은 만들지 않고 가입 대기 정보만 세션에 저장
	 *    - 약관 동의 전이라 terms는 null
	 *    - 제공자 이름을 추천 무호로 SIGNUP_REQUIRED 응답
	 */
	public OAuthCallbackResponse callback(OAuthProvider provider, String code, String state,
			HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		consumeState(session, provider, state);

		OAuthProfile profile = oauthClient.fetchProfile(provider, code, state);
		Optional<UserResponse> existing = authAccountService.loginIfRegistered(provider, profile);

		if (existing.isPresent()) {
			UserResponse user = existing.get();
			logIn(request, session, user.id());
			return OAuthCallbackResponse.loggedIn(user);
		}

		session.setAttribute(PENDING_SIGNUP,
				new PendingSignup(provider, profile.providerUserId(), profile.email(), null));
		return OAuthCallbackResponse.signupRequired(profile.nickname());
	}

	/**
	 * 콜백 state 검증 후 삭제 (한 번만 사용 가능)
	 * 1. 로그인 시작 때 만든 세션이 없으면 400 INVALID_OAUTH_STATE
	 * 2. 세션 잠금 안에서 저장된 제공자·state와 요청 값 비교, 하나라도 다르면 400
	 * 3. 일치하면 state 삭제 → 같은 콜백을 다시 보내도 재사용 불가
	 */
	private void consumeState(HttpSession session, OAuthProvider provider, String state) {
		if (session == null) {
			throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
		}

		synchronized (WebUtils.getSessionMutex(session)) {
			if (!(session.getAttribute(OAUTH_STATE) instanceof OAuthState saved) || saved.provider() != provider
					|| !saved.state().equals(state)) {
				throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
			}
			session.removeAttribute(OAUTH_STATE);
		}
	}

	// ------------------------------------------------------------
	// 3. 가입 (약관 동의 → 무호 → 계정 생성)
	// ------------------------------------------------------------

	/**
	 * 가입 1단계: 약관 동의 결정 보관 (계정은 아직 만들지 않음)
	 * 1. 가입 대기 정보 확인, 없으면 400 SIGNUP_SESSION_EXPIRED
	 * 2. 항목별 결정에 동의 시각(지금) 기록
	 * 3. 약관 검사 (TermsCatalog.verify)
	 *    - 항목 빠짐·중복 400, 지난 버전 409, 필수 미동의 400
	 * 4. 가입 대기 정보에 결정 저장, 다시 보내면 마지막 결정으로 교체
	 */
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

	/**
	 * 가입 2단계 입력 중: 무호 사용 가능 여부 확인
	 * - nickname: 컨트롤러 @Valid에서 공백 제거·2~12자 검사 완료된 값
	 * 1. 가입 대기 정보 확인, 없으면 400 SIGNUP_SESSION_EXPIRED (가입 중인 사람만 조회 가능)
	 * 2. 대소문자 무시 비교로 이미 쓰는 무호인지 확인 (DB uk_users_nickname_lower와 같은 기준)
	 * 3. 쓸 수 있으면 true, 이미 쓰면 false
	 *    - 확인 뒤 저장 사이에 다른 사람이 먼저 쓰면 가입 단계에서 409 NICKNAME_TAKEN
	 */
	public boolean checkNickname(String nickname, HttpServletRequest request) {
		pendingSignup(request.getSession(false));
		return userService.isNicknameAvailable(nickname);
	}

	/**
	 * 가입 2단계: 무호로 계정 생성 후 로그인
	 * - nickname: 컨트롤러 @Valid에서 공백 제거·2~12자 검사 완료된 값
	 * 1. 가입 대기 정보 확인, 없으면 400 SIGNUP_SESSION_EXPIRED
	 * 2. 약관 동의 없으면 400 TERMS_AGREEMENT_REQUIRED
	 * 3. 동의 후 약관이 바뀌었으면 409 TERMS_VERSION_OUTDATED → 다시 동의
	 * 4. 사용자·소셜 계정·약관 동의 이력을 한 트랜잭션으로 저장 (AuthAccountService.register)
	 * 5. DB 제약 위반은 제약 이름으로 구분
	 *    - 같은 소셜 계정이 그 사이 가입됨: 가입 대기 정보 삭제, 409 SOCIAL_ACCOUNT_ALREADY_LINKED
	 *    - 무호 중복(대소문자 무시): 가입 대기 정보 유지, 409 NICKNAME_TAKEN → 다른 무호로 바로 재시도
	 *    - 그 밖의 제약·이름 없음: 그대로 던짐 (500)
	 * 6. 기존 회원과 같은 방식으로 로그인 세션 설정
	 */
	public UserResponse signup(String nickname, HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		PendingSignup pending = pendingSignup(session);

		if (pending.terms() == null) {
			throw new BusinessException(ErrorCode.TERMS_AGREEMENT_REQUIRED);
		}
		termsCatalog.verify(pending.terms());

		UserResponse user;
		try {
			user = authAccountService.register(
					pending.provider(), pending.providerUserId(), pending.email(), nickname, pending.terms());
		}
		catch (DataIntegrityViolationException ex) {
			switch (ConstraintViolations.nameOf(ex)) {
				case "uk_social_accounts_provider_user" -> {
					session.removeAttribute(PENDING_SIGNUP);
					throw new BusinessException(ErrorCode.SOCIAL_ACCOUNT_ALREADY_LINKED);
				}
				case "uk_users_nickname_lower" -> throw new BusinessException(ErrorCode.NICKNAME_TAKEN);
				case null, default -> throw ex;
			}
		}

		logIn(request, session, user.id());
		return user;
	}

	/**
	 * 콜백에서 저장한 가입 대기 정보 조회
	 * - 세션이 없거나 가입 대기 정보가 없으면 400 SIGNUP_SESSION_EXPIRED → 로그인부터 다시
	 */
	private PendingSignup pendingSignup(HttpSession session) {
		if (session == null || !(session.getAttribute(PENDING_SIGNUP) instanceof PendingSignup pending)) {
			throw new BusinessException(ErrorCode.SIGNUP_SESSION_EXPIRED);
		}
		return pending;
	}

	// ------------------------------------------------------------
	// 4. 공통: 로그인 세션, 세션 저장 값
	// ------------------------------------------------------------

	/**
	 * 로그인 세션 설정 (기존 회원 로그인·가입 완료 공통)
	 * 1. 세션 ID 변경 → 로그인 전 세션 ID를 노린 세션 고정 공격 방지
	 * 2. 로그인 사용자 ID 저장 → 이후 요청에서 LoginInterceptor·@LoginUser가 사용
	 * 3. 가입 대기 정보 삭제
	 */
	private void logIn(HttpServletRequest request, HttpSession session, UUID userId) {
		request.changeSessionId();
		LoginSessions.store(session, userId);
		session.removeAttribute(PENDING_SIGNUP);
	}

	/**
	 * 인가 URL 발급 시 저장하는 로그인 시도 정보
	 * - 세션은 DB(Spring Session JDBC)에 직렬화 저장 → Serializable 필수
	 */
	private record OAuthState(OAuthProvider provider, String state) implements Serializable {
	}

	/**
	 * 미가입자의 가입 대기 정보
	 * - terms: 약관 동의 전 null, 동의 후 항목별 결정
	 * - withTerms: 약관 결정만 바꾼 새 값 (record는 값 변경 불가)
	 */
	private record PendingSignup(OAuthProvider provider, String providerUserId, String email,
			List<TermsDecision> terms) implements Serializable {

		PendingSignup withTerms(List<TermsDecision> decisions) {
			return new PendingSignup(provider, providerUserId, email, decisions);
		}
	}
}
