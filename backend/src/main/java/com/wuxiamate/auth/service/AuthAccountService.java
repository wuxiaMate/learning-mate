package com.wuxiamate.auth.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.auth.oauth.OAuthProfile;
import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.terms.TermsDecision;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.entity.SocialAccount;
import com.wuxiamate.user.entity.User;
import com.wuxiamate.user.entity.UserTermsAgreement;
import com.wuxiamate.user.repository.SocialAccountRepository;
import com.wuxiamate.user.repository.UserRepository;
import com.wuxiamate.user.repository.UserTermsAgreementRepository;
import com.wuxiamate.user.service.UserService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthAccountService {

    private final UserRepository userRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final UserTermsAgreementRepository userTermsAgreementRepository;
    private final UserService userService;
    private final AppTime appTime;

    @Transactional
    public Optional<UserResponse> loginIfRegistered(OAuthProvider provider, OAuthProfile profile) {
        // 제공자 + 제공자 사용자 ID로 연결 계정 조회
        // 찾으면 마지막 로그인 시각 갱신 후 사용자 정보 반환
        return socialAccountRepository.findByProviderAndProviderUserId(provider, profile.providerUserId()).map(account -> {
            account.recordLogin(appTime.now());
            return userService.getUser(account.getUser().getId());
        });
    }

    @Transactional
    public UserResponse register(OAuthProvider provider, String providerUserId, String email, String nickname,
            List<TermsDecision> terms) {
        Instant now = appTime.now();
        // 사용자 생성 + 소셜 계정 연결 + 약관 동의 이력을 한 트랜잭션으로 처리
        User user = userRepository.save(User.signUp(nickname));
        // 저장 즉시 SQL 실행: 중복 제약 위반을 서비스에서 처리하기 위함
        socialAccountRepository.saveAndFlush(SocialAccount.link(user, provider, providerUserId, email, now));
        // 항목별 1행 (마케팅은 거부도 기록)
        userTermsAgreementRepository.saveAll(terms.stream().map(decision -> UserTermsAgreement.record(user, decision)).toList());
        return UserResponse.of(user, List.of(provider));
    }
}