package com.wuxiamate.subject.dto.request;

import static com.wuxiamate.global.validation.InputLimits.SUBJECT_NAME_MAX;

import com.wuxiamate.global.validation.TextLength;
import com.wuxiamate.subject.enums.SubjectColor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 과목 관리에서 직접 추가할 이름과 표시 색상 */
public record SubjectCreateRequest(
		@NotBlank @TextLength(min = 1, max = SUBJECT_NAME_MAX) String name,
		@NotNull SubjectColor colorKey) {
}
