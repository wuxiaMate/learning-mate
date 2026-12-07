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
	
	/** 개발용 로그인: 무호로 사용자 조회, 없으면 404 USER_NOT_FOUND */
	public UserResponse getUserByNickname(String nickname) {
		User user = userRepository.findByNickname(nickname)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
		return toResponse(user);
	}

	/**
	 * 무호 사용 가능 여부 (가입 중 확인, 무호 변경에서 재사용)
	 * 1. 대소문자 무시로 같은 무호가 있는지 조회
	 * 2. 없으면 true, 있으면 false
	 * - 조회 뒤 저장 사이 경쟁은 막지 못함 → 저장 시 DB 유니크 제약으로 최종 판단
	 */
	public boolean isNicknameAvailable(String nickname) {
		return !userRepository.existsByNicknameLower(nickname);
	}
	
	// 로그인·/me 응답 생성 (연결된 소셜 로그인 제공자 목록 포함)
	private UserResponse toResponse(User user) {
		List<OAuthProvider> providers = socialAccountRepository.findAllByUserId(user.getId())
				.stream()
				.map(SocialAccount::getProvider)
				.toList();
		return UserResponse.of(user, providers);
	}
}
