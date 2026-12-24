package com.wuxiamate.user.dto.response;

import java.util.List;
import java.util.UUID;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.user.dto.Occupation;
import com.wuxiamate.user.dto.User;

// 시간대는 Asia/Seoul 고정이라 응답에서 제외
// occupation이 null이면 프론트가 직업 입력 화면으로 이동
public record UserResponse(UUID id, String nickname, Occupation occupation, List<OAuthProvider> providers) {
	public static UserResponse of(User user, List<OAuthProvider> providers) {
		return new UserResponse(user.getId(), user.getNickname(), user.getOccupation(), providers);
	}
}
