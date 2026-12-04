package com.wuxiamate.user.dto.response;

import java.util.List;
import java.util.UUID;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.user.entity.User;

// 시간대는 Asia/Seoul 고정이라 응답에서 제외
public record UserResponse(UUID id, String nickname, List<OAuthProvider> providers) {
	public static UserResponse of(User user, List<OAuthProvider> providers) {
		return new UserResponse(user.getId(), user.getNickname(), providers);
	}
}
