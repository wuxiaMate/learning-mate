package com.wuxiamate.auth.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.entity.UserGrowth;
import com.wuxiamate.growth.repository.UserGrowthRepository;
import com.wuxiamate.terms.TermsDecision;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.entity.SocialAccount;
import com.wuxiamate.user.entity.User;
import com.wuxiamate.user.entity.UserDailyGoal;
import com.wuxiamate.user.entity.UserSettings;
import com.wuxiamate.user.entity.UserTermsAgreement;
import com.wuxiamate.user.repository.SocialAccountRepository;
import com.wuxiamate.user.repository.UserDailyGoalRepository;
import com.wuxiamate.user.repository.UserRepository;
import com.wuxiamate.user.repository.UserSettingsRepository;
import com.wuxiamate.user.repository.UserTermsAgreementRepository;
import com.wuxiamate.user.service.UserService;

import lombok.RequiredArgsConstructor;

/**
 * 로그인·가입·복구의 DB 작업 (트랜잭션 단위)
 * - AuthService는 세션과 흐름, 이 클래스는 저장·조회 담당
 * - 따로 둔 이유: @Transactional은 다른 빈에서 호출해야 적용됨 (같은 클래스 안 호출은 프록시를 거치지 않음)
 */
@Service
@RequiredArgsConstructor
public class AuthAccountService {

	private final UserRepository userRepository;
	private final SocialAccountRepository socialAccountRepository;
	private final UserTermsAgreementRepository termsAgreementRepository;
	private final UserSettingsRepository settingsRepository;
	private final UserGrowthRepository growthRepository;
	private final UserDailyGoalRepository dailyGoalRepository;
	private final UserService userService;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 로그인
	// ------------------------------------------------------------

	/**
	 * 소셜 계정에 연결된 사용자 조회 (콜백에서 회원·탈퇴 신청·미가입 구분용)
	 * 1. 제공자 + 제공자 사용자 ID로 연결된 소셜 계정 조회
	 * 2. 지연 로딩된 사용자를 트랜잭션 안에서 실제 객체로 꺼내 반환
	 *    - open-in-view가 꺼져 있어 트랜잭션 밖에서 지연 로딩하면 오류
	 * 3. 연결된 계정이 없으면 empty (미가입)
	 */
	@Transactional(readOnly = true)
	public Optional<User> findUser(OAuthProvider provider, String providerUserId) {
		return socialAccountRepository.findByProviderAndProviderUserId(provider, providerUserId)
				.map(account -> Hibernate.unproxy(account.getUser(), User.class));
	}

	/**
	 * 로그인 기록
	 * 1. 소셜 계정의 마지막 로그인 시각 갱신
	 * 2. 로그인 응답용 사용자 정보 반환 (연결된 소셜 로그인 제공자 포함)
	 */
	@Transactional
	public UserResponse recordLogin(OAuthProvider provider, String providerUserId) {
		SocialAccount account = socialAccountRepository.findByProviderAndProviderUserId(provider, providerUserId)
				.orElseThrow();
		account.recordLogin(appTime.now());
		return userService.getUser(account.getUser().getId());
	}

	// ------------------------------------------------------------
	// 2. 가입
	// ------------------------------------------------------------

	/**
	 * 계정 생성 (한 트랜잭션, 하나라도 실패하면 전부 취소)
	 * 1. 사용자 (무호, 문파)
	 * 2. 소셜 계정 연결 → saveAndFlush로 바로 INSERT
	 *    - 무호·소셜 계정 중복 제약 위반을 여기서 터뜨려 AuthService가 오류 코드로 바꿈
	 * 3. 약관 동의 이력: 항목별 1행 (마케팅 거부도 기록)
	 * 4. 기본 설정, 성장 정보(내공 0, 삼류), 하루 목표(120분, 가입일부터)
	 */
	@Transactional
	public UserResponse register(OAuthProvider provider, String providerUserId, String email, String nickname,
			User.Sect sect, List<TermsDecision> terms) {
		Instant now = appTime.now();
		User user = userRepository.save(User.signUp(nickname, sect));
		socialAccountRepository.saveAndFlush(SocialAccount.link(user, provider, providerUserId, email, now));
		termsAgreementRepository.saveAll(terms.stream().map(decision -> UserTermsAgreement.record(user, decision)).toList());

		settingsRepository.save(UserSettings.defaults(user.getId()));
		growthRepository.save(UserGrowth.start(user.getId()));
		dailyGoalRepository.save(UserDailyGoal.initial(user.getId(), appTime.today()));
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
	public Optional<User> findRecoverable(UUID userId) {
		return userRepository.findById(userId).filter(user -> user.isRecoverable(appTime.now()));
	}

	/**
	 * 탈퇴 신청 철회 후 로그인 기록
	 * 1. 복구 가능한 사용자인지 다시 확인 (그 사이 30일이 지났을 수 있음), 아니면 empty
	 * 2. 상태 ACTIVE, 탈퇴 시각 비움 → 기록·내공·무호 그대로 사용
	 * 3. 로그인 기록 후 사용자 정보 반환
	 */
	@Transactional
	public Optional<UserResponse> restore(UUID userId, OAuthProvider provider, String providerUserId) {
		Optional<User> recoverable = userRepository.findById(userId).filter(user -> user.isRecoverable(appTime.now()));
		if (recoverable.isEmpty()) {
			return Optional.empty();
		}
		recoverable.get().restore();
		return Optional.of(recordLogin(provider, providerUserId));
	}
}
