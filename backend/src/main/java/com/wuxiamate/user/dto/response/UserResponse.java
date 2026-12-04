package com.wuxiamate.user.dto.response;

import java.util.List;
import java.util.UUID;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.user.entity.User;

// 시간대는 Asia/Seoul 하나로 고정이라 응답에 넣지 않아요 (00 ERD 7장, users.timezone 삭제)
public record UserResponse(UUID id, String nickname, List<OAuthProvider> providers) {
	public static UserResponse of(User user, List<OAuthProvider> providers) {
		return new UserResponse(user.getId(), user.getNickname(), providers);
	}
}
