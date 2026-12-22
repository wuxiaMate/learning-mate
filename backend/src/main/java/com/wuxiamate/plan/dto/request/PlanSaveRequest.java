package com.wuxiamate.plan.dto.request;

import java.time.LocalDate;

import com.wuxiamate.studyagent.service.StudyProgress.Origin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** 계획 한 건의 날짜와 공통 입력, 수정 시 필요한 조회 버전 */
public record PlanSaveRequest(
		@NotNull LocalDate date,
		@NotNull @Valid PlanDetailsRequest details,
		@PositiveOrZero Integer version, @Valid Origin study) {
}
