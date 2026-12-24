package com.wuxiamate.subject.dto.request;

import static com.wuxiamate.global.validation.InputLimits.SUBJECT_NAME_MAX;

import com.wuxiamate.global.validation.TextLength;
import com.wuxiamate.subject.enums.SubjectColor;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 과목 수정 요청. position은 1부터 시작하는 목록 위치 */
public record SubjectUpdateRequest(
		@NotBlank @TextLength(min = 1, max = SUBJECT_NAME_MAX) String name,
		@NotNull SubjectColor colorKey,
		@NotNull @Min(1) Integer position) {
}
