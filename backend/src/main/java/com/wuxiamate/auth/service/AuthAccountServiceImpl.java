package com.wuxiamate.auth.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.growth.dao.UserGrowthDao;
import com.wuxiamate.growth.dto.UserGrowth;
import com.wuxiamate.terms.TermsDecision;
import com.wuxiamate.user.dao.SocialAccountDao;
import com.wuxiamate.user.dao.UserDailyGoalDao;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dao.UserSettingsDao;
import com.wuxiamate.user.dao.UserTermsAgreementDao;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.dto.Occupation;
import com.wuxiamate.user.dto.SocialAccount;
import com.wuxiamate.user.dto.User;
import com.wuxiamate.user.dto.UserDailyGoal;
import com.wuxiamate.user.dto.UserSettings;
import com.wuxiamate.user.dto.UserTermsAgreement;

import lombok.RequiredArgsConstructor;

/**
 * 로그인·가입·복구의 DB 작업 (트랜잭션 단위)
 * - AuthService는 세션과 흐름, 이 클래스는 저장·조회 담당
 * - 따로 둔 이유: @Transactional은 다른 빈에서 호출해야 적용됨 (같은 클래스 안 호출은 프록시를 거치지 않음)
 */
@Service
@RequiredArgsConstructor
public class AuthAccountServiceImpl implements AuthAccountService {

	private final UserDao userDao;
	private final SocialAccountDao socialAccountDao;
	private final UserTermsAgreementDao termsAgreementDao;
	private final UserSettingsDao settingsDao;
	private final UserGrowthDao growthDao;
	private final UserDailyGoalDao dailyGoalDao;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 로그인
	// ------------------------------------------------------------

	/**
	 * 소셜 계정에 연결된 사용자 조회 (콜백에서 회원·탈퇴 신청·미가입 구분용)
	 * 1. 제공자 + 제공자 사용자 ID로 연결된 소셜 계정 조회
	 * 2. 소셜 계정의 사용자 ID로 사용자 조회
	 * 3. 연결된 계정이 없으면 empty (미가입)
	 */
	@Transactional(readOnly = true)
	@Override
	public Optional<User> findUser(OAuthProvider provider, String providerUserId) {
		return socialAccountDao.findByProviderAndProviderUserId(provider, providerUserId)
				.flatMap(account -> userDao.findById(account.getUserId()));
	}

	/**
	 * 로그인 기록
	 * 1. 소셜 계정의 마지막 로그인 시각 갱신
	 * 2. 로그인 응답용 사용자 정보 반환 (연결된 소셜 로그인 제공자 포함)
	 */
	@Transactional
	@Override
	public UserResponse recordLogin(OAuthProvider provider, String providerUserId) {
		SocialAccount account = socialAccountDao.findByProviderAndProviderUserId(provider, providerUserId)
				.orElseThrow();
		User user = userDao.findByIdForUpdate(account.getUserId())
				.filter(current -> current.getStatus() == User.Status.ACTIVE)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		return recordLogin(user, account, appTime.now());
	}

	private UserResponse recordLogin(User user, SocialAccount account, Instant now) {
		account.recordLogin(now);
		socialAccountDao.updateLastLogin(account);
		return UserResponse.of(user, List.of(account.getProvider()));
	}

	// ------------------------------------------------------------
	// 2. 가입
	// ------------------------------------------------------------

	/**
	 * 계정 생성 (한 트랜잭션, 하나라도 실패하면 전부 취소)
	 * 1. 사용자 (무호, 직업, 문파)
	 * 2. 소셜 계정 연결 (무호·소셜 계정 중복은 AuthService에서 처리)
	 * 3. 약관 동의 이력: 항목별 1행 (마케팅 거부도 기록)
	 * 4. 기본 설정, 성장 정보(내공 0, 삼류), 하루 목표(120분, 가입일부터)
	 */
	@Transactional
	@Override
	public UserResponse register(OAuthProvider provider, String providerUserId, String email, String nickname,
			Occupation occupation, User.Sect sect, List<TermsDecision> terms) {
		Instant now = appTime.now();
		User user = User.signUp(nickname, sect, occupation, now);
		userDao.insert(user);
		socialAccountDao.insert(SocialAccount.link(user, provider, providerUserId, email, now));
		for (TermsDecision decision : terms) {
			termsAgreementDao.insert(UserTermsAgreement.record(user, decision));
		}

		settingsDao.insert(UserSettings.defaults(user.getId(), now));
		growthDao.insert(UserGrowth.start(user.getId(), now));
		dailyGoalDao.insert(UserDailyGoal.initial(user.getId(), appTime.today(), now));
		return UserResponse.of(user, List.of(provider));
	}

	// ------------------------------------------------------------
	// 3. 탈퇴 계정 복구
	// ------------------------------------------------------------

	/**
	 * 복구할 수 있는 사용자 조회
	 * - 탈퇴 신청 중이고 30일이 지나지 않았을 때만 반환, 아니면 empty
	 */
	@Transactional(readOnly = true)
	@Override
	public Optional<User> findRecoverable(UUID userId) {
		return userDao.findById(userId).filter(user -> user.isRecoverable(appTime.now()));
	}

	/**
	 * 탈퇴 신청 철회 후 로그인 기록
	 * 1. 복구 가능한 사용자인지 다시 확인 (그 사이 30일이 지났을 수 있음), 아니면 empty
	 * 2. 상태 ACTIVE, 탈퇴 시각 비움 → 기록·내공·무호 그대로 사용
	 * 3. 로그인 기록 후 사용자 정보 반환
	 */
	@Transactional
	@Override
	public Optional<UserResponse> restore(UUID userId, Instant withdrawnAt, OAuthProvider provider, String providerUserId) {
		User user = userDao.findByIdForUpdate(userId).orElse(null);
		Instant now = appTime.now();
		if (user == null || !user.isRecoverable(now) || !withdrawnAt.equals(user.getWithdrawnAt())) {
			return Optional.empty();
		}
		SocialAccount account = socialAccountDao.findByProviderAndProviderUserId(provider, providerUserId)
				.filter(link -> userId.equals(link.getUserId()))
				.orElseThrow();
		user.restore();
		userDao.updateStatus(user, now);
		return Optional.of(recordLogin(user, account, now));
	}
}
