package com.wuxiamate.exam.dto.request;

import static com.wuxiamate.global.validation.InputLimits.EXAM_NAME_MAX;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.global.validation.TextLength;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 시험 등록과 수정에 공통으로 사용하는 이름·한국 날짜·연결 과목 ID
 * studyAgent는 학습 에이전트에서 추가할 때만 true, 수정할 때는 쓰지 않음
 */
public record ExamSaveRequest(
		@NotBlank @TextLength(min = 1, max = EXAM_NAME_MAX) String name,
		@NotNull LocalDate examDate,
		List<@NotNull UUID> subjectIds,
		Boolean studyAgent) {
}
