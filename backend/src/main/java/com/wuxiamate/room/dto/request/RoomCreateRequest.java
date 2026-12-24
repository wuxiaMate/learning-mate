package com.wuxiamate.room.dto.request;

import java.util.UUID;

import com.wuxiamate.room.enums.RoomCategory;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 생성 요청 키와 방의 초기 설정 및 첫 공지 */
public record RoomCreateRequest(
		@NotNull UUID requestKey,
		@NotBlank @Size(max = 40) String name,
		@NotNull RoomCategory category,
		@Min(60) @Max(960) int goalMinutes,
		@Min(2) @Max(30) Integer capacity,
		@Pattern(regexp = "[0-9]{4,8}") String password,
		@Size(max = 200) String description,
		@Size(max = 300) String firstNotice,
		@Size(max = 60) String nicknameRule) {
	/** 1. 목표 분이 한 시간 단위인지 검사, 불일치 시 요청 검증 실패 */
	@AssertTrue
	public boolean isWholeGoalHours() {
		return goalMinutes % 60 == 0;
	}
}
