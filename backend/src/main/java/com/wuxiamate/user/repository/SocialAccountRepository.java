package com.wuxiamate.user.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.user.entity.SocialAccount;

/**
 * social_accounts 테이블 접근
 * - 메서드 이름 규칙(findBy + 필드명)으로 Spring Data JPA가 쿼리 생성
 */
public interface SocialAccountRepository extends JpaRepository<SocialAccount, UUID> {

	/** 콜백에서 "이미 가입한 소셜 계정인가" 확인 */
	Optional<SocialAccount> findByProviderAndProviderUserId(OAuthProvider provider, String providerUserId);

	/** /me 응답 providers 목록용, user.id(user_id 컬럼)로 조회 */
	List<SocialAccount> findAllByUserId(UUID userId);

	/** 계정 정리용 일괄 삭제, 지운 행 수 반환 */
	@Modifying
	@Query("delete from SocialAccount a where a.user.id = :userId")
	int deleteAllOfUser(@Param("userId") UUID userId);
}
