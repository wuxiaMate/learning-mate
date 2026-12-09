package com.wuxiamate.user.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.user.entity.SocialAccount;

@Mapper
public interface SocialAccountDao {

	Optional<SocialAccount> findByProviderAndProviderUserId(@Param("provider") OAuthProvider provider,
			@Param("providerUserId") String providerUserId);

	List<SocialAccount> findAllByUserId(@Param("userId") UUID userId);

	int insert(SocialAccount account);

	int updateLastLogin(SocialAccount account);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
