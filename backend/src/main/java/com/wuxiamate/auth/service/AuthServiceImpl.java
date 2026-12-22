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
import com.wuxiamate.auth.dto.response.RecoveryResponse;
import com.wuxiamate.auth.oauth.OAuthClient;
import com.wuxiamate.auth.oauth.OAuthProfile;
import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ConstraintViolations;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.session.LoginSessions;
import com.wuxiamate.global.constant.SessionConst;
import com.wuxiamate.user.dao.SocialAccountDao;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.terms.TermsCatalog;
import com.wuxiamate.terms.TermsDecision;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.dto.Occupation;
import com.wuxiamate.user.dto.User;
import com.wuxiamate.user.service.AccountPurgeService;
import com.wuxiamate.user.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/**
 * 소셜 로그인·가입·탈퇴 계정 복구 흐름
 * - 로그인: 인가 URL 발급 → 제공자 로그인 → 콜백(state 검증, 프로필 조회) → 활동 중인 회원이면 로그인
 * - 가입: 콜백에서 미가입 확인 → 약관 동의 → 무호 → 문파 → 계정 생성 후 로그인
 * - 복구: 콜백에서 탈퇴 신청 후 30일 이내 확인 → 복구 화면 → [복구] 로그인 / [새로 시작] 옛 계정 삭제 후 가입
 * - 세션 값
 *   - OAUTH_STATE: 인가 URL 발급 시 저장, 콜백에서 1회 사용 후 삭제
 *   - PENDING_SIGNUP: 미가입자의 소셜 계정 정보·약관 결정, 가입 완료 또는 새 로그인 시도 시 삭제
 *   - PENDING_RECOVERY: 탈퇴 신청 중인 계정과 소셜 프로필, 복구·새로 시작·새 로그인 시도 시 삭제
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

	private static final String OAUTH_STATE = "OAUTH_STATE";
	private static final String PENDING_SIGNUP = "PENDING_SIGNUP";
	private static final String PENDING_RECOVERY = "PENDING_RECOVERY";

	private final OAuthClient oauthClient;
	private final SocialAccountDao socialAccountDao;
	private final UserService userService;
	private final AuthAccountService authAccountService;
	private final AccountPurgeService accountPurgeService;
	private final TermsCatalog termsCatalog;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 소셜 로그인 시작
	// ------------------------------------------------------------

	/**
	 * 제공자 인가 URL 발급
	 * 1. 로그인 시도마다 새 state(무작위 UUID) 생성
	 * 2. state를 담은 제공자 인가 URL 생성
	 * 3. 세션 잠금 안에서 이전 가입·복구 대기 정보 삭제, 새 state 저장
	 *    - 잠금 이유: 같은 세션의 콜백 state 검증과 동시에 실행되지 않게 함
	 * 4. URL 반환 → 프론트가 브라우저를 제공자 로그인 화면으로 이동
	 */
	@Override
	public String authorizeUrl(OAuthProvider provider, HttpSession session) {
		return startOAuth(provider, session, null);
	}

	@Override
	public String startWithdrawal(UUID userId, HttpSession session) {
		var links = socialAccountDao.findAllByUserId(userId);
		if (links.isEmpty()) {
			// 소셜 연결이 없는 개발용 계정
			userService.withdraw(userId);
			session.invalidate();
			return null;
		}
		if (links.size() != 1) throw new BusinessException(ErrorCode.WITHDRAWAL_ACCOUNT_MISMATCH);
		return startOAuth(links.getFirst().getProvider(), session, userId);
	}

	private String startOAuth(OAuthProvider provider, HttpSession session, UUID withdrawalId) {
		String state = UUID.randomUUID().toString();
		String url = withdrawalId == null ? oauthClient.authorizeUrl(provider, state)
				: oauthClient.withdrawalUrl(provider, state);

		synchronized (WebUtils.getSessionMutex(session)) {
			session.removeAttribute(PENDING_SIGNUP);
			session.removeAttribute(PENDING_RECOVERY);
			session.setAttribute(OAUTH_STATE, new OAuthState(provider, state, withdrawalId, appTime.now().plusSeconds(600)));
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
	 * 3. 연결된 계정 상태에 따라 분기
	 *    - 계정 없음: 가입 대기 정보 저장 후 SIGNUP_REQUIRED (계정은 아직 만들지 않음)
	 *    - 활동 중: 로그인 기록·세션 설정 후 LOGGED_IN
	 *    - 탈퇴 신청 후 30일 이내: 로그인하지 않고 복구 대기 정보 저장 후 RECOVERY_AVAILABLE
	 *    - 탈퇴 신청 후 30일 지남: 옛 계정 영구 삭제 후 처음 온 사용자처럼 SIGNUP_REQUIRED
	 */
	@Override
	public OAuthCallbackResponse callback(OAuthProvider provider, String code, String state,
			HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		var flow = consumeState(session, provider, state);
		if (flow.withdrawalId() != null) {
			UUID id = flow.withdrawalId();
			if (!id.equals(session.getAttribute(SessionConst.LOGIN_USER_ID))
					|| !appTime.now().isBefore(flow.expiresAt())) {
				throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
			}
			var link = socialAccountDao.findAllByUserId(id).stream().filter(a -> a.getProvider() == provider)
					.findFirst().orElseThrow(() -> new BusinessException(ErrorCode.WITHDRAWAL_ACCOUNT_MISMATCH));
			oauthClient.verifyAndUnlink(provider, code, state, link.getProviderUserId());
			userService.withdraw(id);
			session.invalidate();
			return new OAuthCallbackResponse(OAuthCallbackResponse.Status.WITHDRAWN, null, null);
		}

		OAuthProfile profile = oauthClient.fetchProfile(provider, code, state);
		Optional<User> registered = authAccountService.findUser(provider, profile.providerUserId());

		if (registered.isEmpty()) {
			return startSignup(session, provider, profile.providerUserId(), profile.email(), profile.nickname());
		}

		User user = registered.get();
		if (user.getStatus() == User.Status.ACTIVE) {
			UserResponse loggedIn = authAccountService.recordLogin(provider, profile.providerUserId());
			logIn(request, session, loggedIn.id());
			return OAuthCallbackResponse.loggedIn(loggedIn);
		}

		if (user.isRecoverable(appTime.now())) {
			session.setAttribute(PENDING_RECOVERY, new PendingRecovery(
					user.getId(), user.getWithdrawnAt(), provider, profile.providerUserId(), profile.email(),
					profile.nickname()));
			return OAuthCallbackResponse.recoveryAvailable();
		}

		if (!accountPurgeService.purgeWithdrawn(user.getId(), user.getWithdrawnAt())) {
			throw expireRecovery(session);
		}
		return startSignup(session, provider, profile.providerUserId(), profile.email(), profile.nickname());
	}

	/**
	 * 콜백 state 검증 후 삭제 (한 번만 사용 가능)
	 * 1. 로그인 시작 때 만든 세션이 없으면 400 INVALID_OAUTH_STATE
	 * 2. 세션 잠금 안에서 저장된 제공자·state와 요청 값 비교, 하나라도 다르면 400
	 * 3. 일치하면 state 삭제 → 같은 콜백을 다시 보내도 재사용 불가
	 */
	private OAuthState consumeState(HttpSession session, OAuthProvider provider, String state) {
		if (session == null) {
			throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
		}

		synchronized (WebUtils.getSessionMutex(session)) {
			if (!(session.getAttribute(OAUTH_STATE) instanceof OAuthState saved) || saved.provider() != provider
					|| !saved.state().equals(state)) {
				throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
			}
			session.removeAttribute(OAUTH_STATE);
			return saved;
		}
	}

	/**
	 * 가입 대기 시작 (처음 온 사용자, 탈퇴 계정 정리 후 새로 시작)
	 * 1. 소셜 계정 정보를 가입 대기 정보로 세션에 저장 (약관 동의 전이라 terms는 null)
	 * 2. 제공자 이름을 추천 무호로 SIGNUP_REQUIRED 응답
	 */
	private OAuthCallbackResponse startSignup(HttpSession session, OAuthProvider provider, String providerUserId,
			String email, String suggestedNickname) {
		session.setAttribute(PENDING_SIGNUP, new PendingSignup(provider, providerUserId, email, null));
		return OAuthCallbackResponse.signupRequired(suggestedNickname);
	}

	// ------------------------------------------------------------
	// 3. 가입 (약관 동의 → 무호 확인 → 문파 선택 후 계정 생성)
	// ------------------------------------------------------------

	/**
	 * 가입 1단계: 약관 동의 결정 보관 (계정은 아직 만들지 않음)
	 * 1. 가입 대기 정보 확인, 없으면 400 SIGNUP_SESSION_EXPIRED
	 * 2. 항목별 결정에 동의 시각(지금) 기록
	 * 3. 약관 검사 (TermsCatalog.verify)
	 *    - 항목 빠짐·중복 400, 지난 버전 409, 필수 미동의 400
	 * 4. 가입 대기 정보에 결정 저장, 다시 보내면 마지막 결정으로 교체
	 */
	@Override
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
	@Override
	public boolean checkNickname(String nickname, HttpServletRequest request) {
		pendingSignup(request.getSession(false));
		return userService.isNicknameAvailable(nickname);
	}

	/**
	 * 가입 4단계: 무호·직업·문파로 계정 생성 후 로그인
	 * - nickname: 컨트롤러 @Valid에서 공백 제거·2~12자 검사 완료된 값
	 * 1. 가입 대기 정보 확인, 없으면 400 SIGNUP_SESSION_EXPIRED
	 * 2. 약관 동의 없으면 400 TERMS_AGREEMENT_REQUIRED
	 * 3. 동의 후 약관이 바뀌었으면 409 TERMS_VERSION_OUTDATED → 다시 동의
	 * 4. 사용자·소셜 계정·약관 동의 이력·설정·성장·하루 목표를 한 트랜잭션으로 저장 (AuthAccountService.register)
	 * 5. DB 제약 위반은 제약 이름으로 구분
	 *    - 같은 소셜 계정이 그 사이 가입됨: 가입 대기 정보 삭제, 409 SOCIAL_ACCOUNT_ALREADY_LINKED
	 *    - 무호 중복(대소문자 무시): 가입 대기 정보 유지, 409 NICKNAME_TAKEN → 다른 무호로 바로 재시도
	 *    - 그 밖의 제약·이름 없음: 그대로 던짐 (500)
	 * 6. 기존 회원과 같은 방식으로 로그인 세션 설정
	 */
	@Override
	public UserResponse signup(String nickname, Occupation occupation, User.Sect sect, HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		PendingSignup pending = pendingSignup(session);

		if (pending.terms() == null) {
			throw new BusinessException(ErrorCode.TERMS_AGREEMENT_REQUIRED);
		}
		termsCatalog.verify(pending.terms());

		UserResponse user;
		try {
			user = authAccountService.register(
					pending.provider(), pending.providerUserId(), pending.email(), nickname, occupation, sect,
					pending.terms());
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
	// 4. 탈퇴 계정 복구 (복구 화면 → 복구 또는 새로 시작)
	// ------------------------------------------------------------

	/**
	 * 복구 화면 정보 조회
	 * 1. 복구 대기 정보 확인, 없으면 400 RECOVERY_SESSION_EXPIRED
	 * 2. 아직 복구할 수 있는 계정인지 확인 (그 사이 30일이 지났으면 400 RECOVERY_SESSION_EXPIRED)
	 * 3. 옛 무호와 복구 가능 마지막 시각 반환
	 */
	@Override
	public RecoveryResponse recovery(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		PendingRecovery pending = pendingRecovery(session);

		User user = authAccountService.findRecoverable(pending.userId())
				.filter(account -> pending.withdrawnAt().equals(account.getWithdrawnAt()))
				.orElseThrow(() -> expireRecovery(session));
		return new RecoveryResponse(user.getNickname(), user.recoverableUntil());
	}

	/**
	 * [복구]: 탈퇴 신청 철회 후 로그인
	 * 1. 복구 대기 정보 확인, 없으면 400 RECOVERY_SESSION_EXPIRED
	 * 2. 상태 ACTIVE로 되돌리고 로그인 기록 (그 사이 30일이 지났으면 400 RECOVERY_SESSION_EXPIRED)
	 * 3. 로그인 세션 설정, 복구 대기 정보 삭제 → 기록·내공·무호 그대로 연무장
	 */
	@Override
	public UserResponse restoreAccount(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		PendingRecovery pending = pendingRecovery(session);

		UserResponse user = authAccountService.restore(pending.userId(), pending.withdrawnAt(),
				pending.provider(), pending.providerUserId())
				.orElseThrow(() -> expireRecovery(session));
		logIn(request, session, user.id());
		return user;
	}

	/**
	 * [새로 시작]: 옛 계정 영구 삭제 후 가입 시작
	 * 1. 복구 대기 정보 확인, 없으면 400 RECOVERY_SESSION_EXPIRED
	 * 2. 옛 계정과 모든 기록 삭제 (AccountPurgeService) → 소셜 계정 연결·무호가 풀림
	 * 3. 복구 대기 정보 삭제, 같은 소셜 프로필로 가입 대기 시작
	 * 4. SIGNUP_REQUIRED 응답 → 약관 동의부터 새로 가입
	 */
	@Override
	public OAuthCallbackResponse restartAccount(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		PendingRecovery pending = pendingRecovery(session);

		if (!accountPurgeService.purgeWithdrawn(pending.userId(), pending.withdrawnAt())) {
			throw expireRecovery(session);
		}
		session.removeAttribute(PENDING_RECOVERY);
		return startSignup(session, pending.provider(), pending.providerUserId(), pending.email(),
				pending.profileNickname());
	}

	/**
	 * 콜백에서 저장한 복구 대기 정보 조회
	 * - 세션이 없거나 복구 대기 정보가 없으면 400 RECOVERY_SESSION_EXPIRED → 로그인부터 다시
	 */
	private PendingRecovery pendingRecovery(HttpSession session) {
		if (session == null || !(session.getAttribute(PENDING_RECOVERY) instanceof PendingRecovery pending)) {
			throw new BusinessException(ErrorCode.RECOVERY_SESSION_EXPIRED);
		}
		return pending;
	}

	/**
	 * 복구 기간이 지난 경우 정리
	 * - 복구 대기 정보 삭제 후 던질 예외 반환 (다음 로그인에서 옛 계정 정리 후 새로 가입)
	 */
	private BusinessException expireRecovery(HttpSession session) {
		session.removeAttribute(PENDING_RECOVERY);
		return new BusinessException(ErrorCode.RECOVERY_SESSION_EXPIRED);
	}

	// ------------------------------------------------------------
	// 5. 공통: 로그인 세션, 세션 저장 값
	// ------------------------------------------------------------

	/**
	 * 로그인 세션 설정 (기존 회원 로그인·가입 완료·복구 공통)
	 * 1. 세션 ID 변경 → 로그인 전 세션 ID를 노린 세션 고정 공격 방지
	 * 2. 로그인 사용자 ID 저장 → 이후 요청에서 LoginInterceptor·@LoginUser가 사용
	 * 3. 가입·복구 대기 정보 삭제
	 */
	private void logIn(HttpServletRequest request, HttpSession session, UUID userId) {
		request.changeSessionId();
		LoginSessions.store(session, userId);
		session.removeAttribute(PENDING_SIGNUP);
		session.removeAttribute(PENDING_RECOVERY);
	}

	/**
	 * 인가 URL 발급 시 저장하는 로그인 시도 정보
	 * - 세션은 DB(Spring Session JDBC)에 직렬화 저장 → Serializable 필수
	 */
	private record OAuthState(OAuthProvider provider, String state, UUID withdrawalId, Instant expiresAt) implements Serializable {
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

	/**
	 * 탈퇴 신청 중인 계정의 복구 대기 정보
	 * - userId·withdrawnAt: 복구 대기 화면을 연 탈퇴 건
	 * - provider·providerUserId·email·profileNickname: [새로 시작] 시 같은 소셜 프로필로 가입 대기를 만드는 데 사용
	 */
	private record PendingRecovery(UUID userId, Instant withdrawnAt, OAuthProvider provider, String providerUserId, String email,
			String profileNickname) implements Serializable {
	}
}
