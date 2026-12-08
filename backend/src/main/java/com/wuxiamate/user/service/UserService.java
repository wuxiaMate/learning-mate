package com.wuxiamate.user.service;

import java.util.List;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ConstraintViolations;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.entity.SocialAccount;
import com.wuxiamate.user.entity.User;
import com.wuxiamate.user.repository.SocialAccountRepository;
import com.wuxiamate.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * 사용자 조회와 무호 변경 처리
 * - 조회는 읽기 전용 트랜잭션 사용
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

	private final UserRepository userRepository;
	private final SocialAccountRepository socialAccountRepository;

	// ------------------------------------------------------------
	// 1. 사용자 정보 조회
	// ------------------------------------------------------------

	/**
	 * 로그인 사용자 정보 조회
	 * 1. 사용자 ID로 사용자 조회 (없으면 NoSuchElementException)
	 * 2. 연결된 소셜 로그인 제공자를 포함한 사용자 응답 반환
	 */
	public UserResponse getUser(UUID userId) {
		return toResponse(userRepository.findById(userId).orElseThrow());
	}

	/**
	 * 개발용 로그인 사용자 정보 조회
	 * 1. 무호로 사용자 조회 (없으면 404 USER_NOT_FOUND)
	 * 2. 연결된 소셜 로그인 제공자를 포함한 사용자 응답 반환
	 */
	public UserResponse getUserByNickname(String nickname) {
		User user = userRepository.findByNickname(nickname)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
		return toResponse(user);
	}

	// ------------------------------------------------------------
	// 2. 가입 무호 확인
	// ------------------------------------------------------------

	/**
	 * 가입 시 무호 사용 가능 여부 조회
	 * 1. 전체 사용자의 무호를 대소문자 구분 없이 조회
	 * 2. 같은 무호가 없으면 true, 있으면 false 반환
	 */
	public boolean isNicknameAvailable(String nickname) {
		return !userRepository.existsByNicknameLower(nickname);
	}

	// ------------------------------------------------------------
	// 3. 로그인 사용자 무호 확인 및 변경
	// ------------------------------------------------------------

	/**
	 * 설정에서 새 무호 사용 가능 여부 조회
	 * 1. 요청한 사용자 ID를 제외하고 무호를 대소문자 구분 없이 조회
	 * 2. 다른 사용자가 쓰고 있으면 false, 없으면 true 반환
	 */
	public boolean isNicknameAvailableForUser(UUID userId, String nickname) {
		return !userRepository.existsByNicknameLowerExcludingUser(nickname, userId);
	}

	/**
	 * 로그인 사용자 무호 저장
	 * 1. 사용자 ID로 사용자 조회 (없으면 404 USER_NOT_FOUND)
	 * 2. 엔티티의 무호 변경 후 SQL 실행으로 DB 제약 확인
	 * 3. 무호 유니크 인덱스 위반 시 409 NICKNAME_TAKEN으로 변환, 그 밖의 제약 위반은 전파
	 * 4. 변경된 무호와 연결된 소셜 로그인 제공자를 포함한 사용자 응답 반환
	 */
	@Transactional
	public UserResponse changeNickname(UUID userId, String nickname) {
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

		user.changeNickname(nickname);
		try {
			userRepository.saveAndFlush(user);
		} catch (DataIntegrityViolationException ex) {
			if ("uk_users_nickname_lower".equals(ConstraintViolations.nameOf(ex))) {
				throw new BusinessException(ErrorCode.NICKNAME_TAKEN);
			}
			throw ex;
		}

		return toResponse(user);
	}

	/**
	 * 사용자 조회와 무호 변경에 사용하는 응답 생성
	 * 1. 사용자 ID로 연결된 소셜 계정 조회
	 * 2. 소셜 로그인 제공자 목록과 사용자 정보로 응답 생성
	 */
	private UserResponse toResponse(User user) {
		List<OAuthProvider> providers = socialAccountRepository.findAllByUserId(user.getId())
				.stream()
				.map(SocialAccount::getProvider)
				.toList();
		return UserResponse.of(user, providers);
	}
}
