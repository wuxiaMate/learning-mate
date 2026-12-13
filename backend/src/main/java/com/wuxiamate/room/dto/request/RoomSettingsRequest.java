package com.wuxiamate.room.dto.request;

import com.wuxiamate.room.enums.RoomCategory;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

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
	@AssertTrue
	public boolean isWholeGoalHours() {
		return goalMinutes % 60 == 0;
	}

	@AssertTrue
	public boolean isPasswordActionValid() {
		return (passwordAction == PasswordAction.SET) == (password != null);
	}

	public enum PasswordAction {
		KEEP, SET, REMOVE
	}
}
