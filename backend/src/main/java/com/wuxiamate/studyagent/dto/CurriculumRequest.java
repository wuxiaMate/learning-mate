package com.wuxiamate.studyagent.dto;

import static com.wuxiamate.global.validation.InputLimits.EXAM_NAME_MAX;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.global.validation.TextLength;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 1주일 커리큘럼 생성 요청
 * - field: cert·language·growth·ncs
 * - targetCode: 종목 목록에서 고른 코드 (직접 입력이면 null)
 * - stage: 고른 종목의 시험 단계 순서 (필기 1, 실기 2)
 * - slots: 주간 시간표 칸 "요일(0=월)-시"
 */
public record CurriculumRequest(
		@NotBlank @Pattern(regexp = "cert|language|growth|ncs") String field,
		@Size(max = 10) @Pattern(regexp = "[0-9A-Za-z]+") String targetCode,
		@NotBlank @TextLength(min = 1, max = EXAM_NAME_MAX) String targetName,
		@Min(1) @Max(9) Integer stage,
		@Pattern(regexp = "개념|모의고사") String studyMode,
		UUID examId,
		@NotBlank @Pattern(regexp = "대학생|직장인|취준생") String job,
		@TextLength(max = CurriculumRequest.REQUEST_MAX) String request,
		@NotNull LocalDate startDate,
		@NotNull @Size(min = 1, max = 168) List<@NotNull @Pattern(regexp = "[0-6]-(1?[0-9]|2[0-3])") String> slots) {

	public static final int REQUEST_MAX = 300;
}
