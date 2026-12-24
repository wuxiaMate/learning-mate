package com.wuxiamate.auth.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.terms.TermsDecision;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.dto.Occupation;
import com.wuxiamate.user.dto.User;

public interface AuthAccountService {

	Optional<User> findUser(OAuthProvider provider, String providerUserId);

	UserResponse recordLogin(OAuthProvider provider, String providerUserId);

	UserResponse register(OAuthProvider provider, String providerUserId, String email, String nickname,
			Occupation occupation, User.Sect sect, List<TermsDecision> terms);

	Optional<User> findRecoverable(UUID userId);

	Optional<UserResponse> restore(UUID userId, Instant withdrawnAt, OAuthProvider provider, String providerUserId);
}
