package com.wuxiamate.plan.dto.request;

import static com.wuxiamate.global.validation.InputLimits.PLAN_TITLE_MAX;
import static com.wuxiamate.global.validation.InputLimits.SUBJECT_NAME_MAX;

import java.time.LocalTime;
import java.util.UUID;

import com.wuxiamate.global.validation.TextLength;
import com.wuxiamate.plan.enums.PlanColor;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 일반·반복 계획에서 공통으로 입력하는 시간과 표시 정보 */
public record PlanDetailsRequest(
		@NotBlank @TextLength(min = 1, max = PLAN_TITLE_MAX) String title,
		UUID subjectId,
		@TextLength(min = 1, max = SUBJECT_NAME_MAX) String subjectName,
		UUID examId,
		@NotNull PlanColor colorKey,
		@NotNull LocalTime startTime,
		@NotNull LocalTime endTime,
		@NotNull @Min(1) Integer targetMinutes) {
}
