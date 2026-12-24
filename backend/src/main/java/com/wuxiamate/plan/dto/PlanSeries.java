package com.wuxiamate.plan.dto;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.plan.enums.PlanRepeatType;

/** 반복 규칙과 해당 규칙에서 생성하는 공통 계획 값 */
public record PlanSeries(
		UUID id, PlanTemplate template, PlanRepeatType repeatType, String weekdaysJson,
		LocalDate startsOn, LocalDate endsOn, int version, String subjectName, String examName) {

	/** 1. 저장한 요일 배열을 월요일 1부터 일요일 7까지의 숫자로 변환 */
	public List<Integer> weekdays() {
		if (weekdaysJson == null) return List.of();
		return Arrays.stream(weekdaysJson.substring(1, weekdaysJson.length() - 1).split(","))
				.map(String::strip)
				.map(Integer::valueOf)
				.toList();
	}
}
