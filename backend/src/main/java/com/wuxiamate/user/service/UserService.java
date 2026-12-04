package com.wuxiamate.user.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.entity.SocialAccount;
import com.wuxiamate.user.entity.User;
import com.wuxiamate.user.repository.SocialAccountRepository;
import com.wuxiamate.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {
	
	private final UserRepository userRepository;
	private final SocialAccountRepository socialAccountRepository;
	
	public UserResponse getUser(UUID userId) {
		return toResponse(userRepository.findById(userId).orElseThrow());
	}
	
	/** 개발용 로그인: 무호로 사용자를 찾아요. 없으면 404 USER_NOT_FOUND. */
	public UserResponse getUserByNickname(String nickname) {
		User user = userRepository.findByNickname(nickname)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
		return toResponse(user);
	}
	
	// 로그인과 /me 응답에 포함할 연결된 소셜 로그인 제공자 목록을 붙여 응답을 만든다.
	private UserResponse toResponse(User user) {
		List<OAuthProvider> providers = socialAccountRepository.findAllByUserId(user.getId())
				.stream()
				.map(SocialAccount::getProvider)
				.toList();
		return UserResponse.of(user, providers);
	}
}
