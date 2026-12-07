package com.wuxiamate.user.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.wuxiamate.user.entity.UserTermsAgreement;

/**
 * user_terms_agreements 테이블 접근
 * - 이력 테이블이라 저장·조회만 사용 (수정·삭제 메서드 사용 안 함)
 */
public interface UserTermsAgreementRepository extends JpaRepository<UserTermsAgreement, UUID> {

	/** 사용자의 동의 이력 전체, 오래된 순 */
	List<UserTermsAgreement> findAllByUserIdOrderByDecidedAtAsc(UUID userId);
}
