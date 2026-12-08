package com.wuxiamate.user.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.growth.repository.UserGrowthRepository;
import com.wuxiamate.subject.repository.SubjectRepository;
import com.wuxiamate.user.repository.SocialAccountRepository;
import com.wuxiamate.user.repository.UserDailyGoalRepository;
import com.wuxiamate.user.repository.UserRepository;
import com.wuxiamate.user.repository.UserSettingsRepository;
import com.wuxiamate.user.repository.UserTermsAgreementRepository;

import lombok.RequiredArgsConstructor;

/**
 * 계정 영구 삭제 (하드 삭제)
 * - 사용처: 탈퇴 계정 복구 화면의 '새로 시작', 탈퇴 30일 지난 계정
 * - 외래 키가 RESTRICT라 하위 테이블부터 지우고 users를 마지막에 지움
 * - 새 도메인 테이블(과목·수련·계획 등)이 생기면 purge에 삭제 순서대로 추가
 *   - 빠뜨리면 users 삭제 시 외래 키 위반으로 전체가 실패하고 롤백
 */
@Service
@RequiredArgsConstructor
public class AccountPurgeService {

	private final UserTermsAgreementRepository termsAgreementRepository;
	private final UserDailyGoalRepository dailyGoalRepository;
	private final UserSettingsRepository settingsRepository;
	private final UserGrowthRepository growthRepository;
	private final SubjectRepository subjectRepository;
	private final SocialAccountRepository socialAccountRepository;
	private final UserRepository userRepository;

	/**
	 * 사용자와 모든 하위 기록을 한 트랜잭션으로 삭제
	 * 1. 약관 동의 이력
	 * 2. 하루 목표 이력
	 * 3. 설정, 성장 (DB에서도 CASCADE지만 순서를 드러내려고 직접 삭제)
	 * 4. 과목
	 * 5. 소셜 계정 연결 → 같은 소셜 계정으로 새로 가입 가능
	 * 6. 사용자 → 무호도 풀림
	 */
	@Transactional
	public void purge(UUID userId) {
		termsAgreementRepository.deleteAllOfUser(userId);
		dailyGoalRepository.deleteAllOfUser(userId);
		settingsRepository.deleteAllOfUser(userId);
		growthRepository.deleteAllOfUser(userId);
		subjectRepository.deleteAllOfUser(userId);
		socialAccountRepository.deleteAllOfUser(userId);
		userRepository.deleteById(userId);
	}
}
