package com.wuxiamate.subject.dto.request;

import static com.wuxiamate.global.validation.InputLimits.SUBJECT_NAME_MAX;

import com.wuxiamate.global.validation.TextLength;

import jakarta.validation.constraints.NotBlank;

/** 과목 선택 및 즉석 추가에 사용하는 이름 */
public record SubjectNameRequest(@NotBlank @TextLength(min = 1, max = SUBJECT_NAME_MAX) String name) {
}
