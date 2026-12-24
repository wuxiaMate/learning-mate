package com.wuxiamate.studyagent.dto;

import static com.wuxiamate.global.validation.InputLimits.PLAN_TITLE_MAX;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.global.validation.TextLength;
import com.wuxiamate.plan.enums.PlanColor;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 사용자가 미리보기에서 다듬는 커리큘럼 (재계산과 완료에 함께 사용)
 * - requestId: 완료 요청 하나를 구분하는 값 (재계산은 null)
 * - stage·studyMode: 정보처리기사만 있고 다른 시험은 둘 다 null
 */
public record CurriculumDraft(UUID requestId, @Min(1) @Max(2) Integer stage,
		@Pattern(regexp = "개념|모의고사") String studyMode, UUID examId,
		@TextLength(min = 1, max = 100) String subjectName,
		@NotNull @Size(min = 1, max = 168) List<@NotNull @Valid Item> items) {

	/** 1. 단계와 공부방법은 함께 있거나 함께 없어야 함 */
	@AssertTrue
	public boolean isStudyComplete() {
		return (stage == null) == (studyMode == null);
	}

	/**
	 * 계획 하나
	 * - unitKey·activity·resumeMinutes: 생성 결과의 값 (다른 시험은 null)
	 * - lecture: 강의를 넣을지
	 * - title 이하: 화면에 보이는 글. 재계산에는 쓰지 않음
	 */
	public record Item(@NotBlank @Size(max = 40) String slotId, @NotNull LocalDate date, @NotNull LocalTime time,
			@NotNull LocalTime end, @Size(max = 40) String unitKey,
			@Pattern(regexp = "LECTURE|PRACTICE|REVIEW|MOCK|RESUME") String activity,
			@Min(0) @Max(1440) int resumeMinutes, boolean lecture,
			@TextLength(min = 1, max = PLAN_TITLE_MAX) String title, PlanColor colorKey,
			@TextLength(max = 60) String focus, @Size(max = 4) List<@NotNull @Size(max = 100) String> todo,
			@TextLength(max = 100) String check, @TextLength(max = 300) String detail) {
	}
}
