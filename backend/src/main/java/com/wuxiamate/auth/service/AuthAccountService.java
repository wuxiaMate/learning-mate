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
        // 제공자 + 제공자 사용자 ID로 연결 계정 조회
        // 찾으면 마지막 로그인 시각 갱신 후 사용자 정보 반환
        return socialAccountRepository.findByProviderAndProviderUserId(provider, profile.providerUserId()).map(account -> {
            account.recordLogin(Instant.now());
            return userService.getUser(account.getUser().getId());
        });
    }

    @Transactional
    public UserResponse register(OAuthProvider provider, String providerUserId, String email, String nickname) {
        Instant now = Instant.now();
        // 사용자 생성 + 소셜 계정 연결을 한 트랜잭션으로 처리
        User user = userRepository.save(User.signUp(nickname));
        // 저장 즉시 SQL 실행: 중복 제약 위반을 서비스에서 처리하기 위함
        socialAccountRepository.saveAndFlush(SocialAccount.link(user, provider, providerUserId, email, now));
        return UserResponse.of(user, List.of(provider));
    }
}