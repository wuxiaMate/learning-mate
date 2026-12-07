package com.wuxiamate.user.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.wuxiamate.user.entity.UserTermsAgreement;

/**
 * user_terms_agreements 테이블 접근
 * - 이력 테이블이라 수정하지 않음, 삭제는 계정 정리 때만
 */
public interface UserTermsAgreementRepository extends JpaRepository<UserTermsAgreement, UUID> {

	/** 사용자의 동의 이력 전체, 오래된 순 */
	List<UserTermsAgreement> findAllByUserIdOrderByDecidedAtAsc(UUID userId);

	/** 계정 정리용 일괄 삭제, 지운 행 수 반환 */
	@Modifying
	@Query("delete from UserTermsAgreement a where a.user.id = :userId")
	int deleteAllOfUser(@Param("userId") UUID userId);
}
