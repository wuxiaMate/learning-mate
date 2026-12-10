package com.wuxiamate.plan.dto;

import java.util.UUID;

import com.wuxiamate.plan.enums.PlanColor;

/** 입력 검증 후 일반 계획과 반복 규칙이 함께 사용하는 저장 값 */
public record PlanTemplate(
		String title, UUID subjectId, UUID examId, PlanColor colorKey,
		int startMinute, int durationMinutes, int targetMinutes) {
}
