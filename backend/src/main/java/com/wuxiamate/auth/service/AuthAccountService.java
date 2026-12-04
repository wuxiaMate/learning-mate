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

    private final UserRepository userRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final UserService userService;

    public AuthAccountService(UserRepository userRepository, SocialAccountRepository socialAccountRepository, UserService userService) {
        this.userRepository = userRepository;
        this.socialAccountRepository = socialAccountRepository;
        this.userService = userService;
    }

    @Transactional
    public Optional<UserResponse> loginIfRegistered(OAuthProvider provider, OAuthProfile profile) {
        // 제공자와 제공자 사용자 ID로 연결된 계정을 찾는다.
        // 계정을 찾으면 마지막 로그인 시각을 기록하고 연결된 사용자 정보를 반환한다.
        return socialAccountRepository.findByProviderAndProviderUserId(provider, profile.providerUserId()).map(account -> {
            account.recordLogin(Instant.now());
            return userService.getUser(account.getUser().getId());
        });
    }

    @Transactional
    public UserResponse register(OAuthProvider provider, String providerUserId, String email, String nickname) {
        Instant now = Instant.now();
        // 사용자 생성과 소셜 계정 연결을 한 트랜잭션에서 처리한다.
        User user = userRepository.save(User.signUp(nickname));
        // 연결을 저장하고 SQL을 바로 실행해 중복 제약 위반이 있으면 서비스에서 처리할 수 있게 한다.
        socialAccountRepository.saveAndFlush(SocialAccount.link(user, provider, providerUserId, email, now));
        return UserResponse.of(user, List.of(provider));
    }
}