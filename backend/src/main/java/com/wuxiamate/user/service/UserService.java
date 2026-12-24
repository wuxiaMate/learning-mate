package com.wuxiamate.user.service;

import java.util.UUID;

import com.wuxiamate.user.dto.Occupation;
import com.wuxiamate.user.dto.response.UserResponse;

public interface UserService {

	UserResponse getUser(UUID userId);

	void withdraw(UUID userId);

	UserResponse getUserByNickname(String nickname);

	boolean isNicknameAvailable(String nickname);

	boolean isNicknameAvailableForUser(UUID userId, String nickname);

	UserResponse changeNickname(UUID userId, String nickname);

	UserResponse changeOccupation(UUID userId, Occupation occupation);
}
