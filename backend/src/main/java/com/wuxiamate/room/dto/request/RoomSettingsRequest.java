package com.wuxiamate.room.dto.request;

import com.wuxiamate.room.enums.RoomCategory;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 방장 설정 변경과 암호 처리 방식 */
public record RoomSettingsRequest(
		@NotNull @Min(0) Integer version,
		@NotBlank @Size(max = 40) String name,
		@NotNull RoomCategory category,
		@Min(60) @Max(960) int goalMinutes,
		@Min(2) @Max(30) int capacity,
		@Size(max = 200) String description,
		@Size(max = 60) String nicknameRule,
		@NotNull PasswordAction passwordAction,
		@Pattern(regexp = "[0-9]{4,8}") String password) {
	/** 1. 목표 분이 한 시간 단위인지 검사, 불일치 시 요청 검증 실패 */
	@AssertTrue
	public boolean isWholeGoalHours() {
		return goalMinutes % 60 == 0;
	}

	/** 1. 암호 변경 방식과 암호 입력 여부의 일치 검사 */
	@AssertTrue
	public boolean isPasswordActionValid() {
		return (passwordAction == PasswordAction.SET) == (password != null);
	}

	/** 방 암호 유지·변경·해제 선택값 */
	public enum PasswordAction {
		KEEP, SET, REMOVE
	}
}
