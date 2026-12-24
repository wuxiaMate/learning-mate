package com.wuxiamate.focus.dto.request;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.global.validation.TextLength;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record StartFocusSessionRequest(
		@NotNull UUID clientKey,
		@NotNull UUID clientDeviceId,
		@NotNull SessionKind kind,
		@NotBlank @TextLength(max = 100) String title,
		@Min(60) @Max(10800) Integer targetSeconds,
		@NotNull SessionPlace placeCode,
		@NotNull OffsetDateTime startedAt,
		@Pattern(regexp = "PC_WEB|MOBILE_WEB") String clientPlatform,
		@Size(max = 40) String clientAppVersion,
		UUID planId,
		UUID subjectId,
		UUID examId) {
}
