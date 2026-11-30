package com.wuxiamate.auth.service;

import com.wuxiamate.auth.oauth.OAuthProfile;
import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.entity.SocialAccount;
import com.wuxiamate.user.entity.User;
import com.wuxiamate.user.repository.SocialAccountRepository;
import com.wuxiamate.user.repository.UserRepository;
import com.wuxiamate.user.service.UserService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthAccountService {

    private final UserRepository users;
    private final SocialAccountRepository accounts;
    private final UserService userService;

    public AuthAccountService(UserRepository users, SocialAccountRepository accounts, UserService userService) {
        this.users = users;
        this.accounts = accounts;
        this.userService = userService;
    }

    @Transactional
    public Optional<UserResponse> loginIfRegistered(OAuthProvider provider, OAuthProfile profile) {
        return accounts.findByProviderAndProviderUserId(provider, profile.providerUserId()).map(account -> {
            account.recordLogin(Instant.now());
            return userService.getUser(account.getUser().getId());
        });
    }

    @Transactional
    public UserResponse register(OAuthProvider provider, String providerUserId, String email, String nickname) {
        Instant now = Instant.now();
        User user = users.save(User.signUp(nickname, now));
        accounts.saveAndFlush(SocialAccount.link(user, provider, providerUserId, email, now));
        return UserResponse.of(user, List.of(provider));
    }
}