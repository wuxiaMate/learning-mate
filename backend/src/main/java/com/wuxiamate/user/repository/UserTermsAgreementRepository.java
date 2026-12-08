package com.wuxiamate.user.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.wuxiamate.terms.TermsType;
import com.wuxiamate.user.entity.UserTermsAgreement;

/**
 * user_terms_agreements 테이블 접근
 * - 이력 테이블이라 수정하지 않음, 삭제는 계정 정리 때만
 */
public interface UserTermsAgreementRepository extends JpaRepository<UserTermsAgreement, UUID> {

	// ------------------------------------------------------------
	// 1. 약관 동의 이력 조회
	// ------------------------------------------------------------

	/**
	 * 사용자의 전체 약관 결정 조회
	 * 1. 사용자 ID와 일치하는 이력을 결정 시각 오름차순으로 반환
	 */
	List<UserTermsAgreement> findAllByUserIdOrderByDecidedAtAsc(UUID userId);

	/**
	 * 약관 종류별 최신 결정 조회
	 * 1. 사용자 ID와 약관 종류로 범위 제한
	 * 2. 결정 시각과 이력 ID를 내림차순으로 정렬해 첫 행 반환 (이력 없음은 빈 Optional)
	 */
	Optional<UserTermsAgreement> findFirstByUserIdAndTermsTypeOrderByDecidedAtDescIdDesc(
			UUID userId, TermsType termsType);

	// ------------------------------------------------------------
	// 2. 계정 정리
	// ------------------------------------------------------------

	/**
	 * 사용자의 전체 약관 결정 삭제
	 * 1. 사용자 ID와 일치하는 이력 삭제
	 * 2. 삭제된 행 수 반환
	 */
	@Modifying
	@Query("delete from UserTermsAgreement a where a.user.id = :userId")
	int deleteAllOfUser(@Param("userId") UUID userId);
}
