package com.wuxiamate.statistics.controller;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.statistics.dto.response.FocusStatisticsResponse;
import com.wuxiamate.statistics.dto.response.FocusStatisticsResponse.Day;
import com.wuxiamate.statistics.service.FocusStatisticsService;

import lombok.RequiredArgsConstructor;

/** 로그인 사용자의 확정 순공과 목표 달성 조회 API */
@RestController
@RequestMapping("/api/stats/focus")
@RequiredArgsConstructor
public class FocusStatisticsController {

	private final FocusStatisticsService focusStatisticsService;

	// ------------------------------------------------------------
	// 1. 오늘 및 기간 통계 조회
	// ------------------------------------------------------------

	/**
	 * 1. 로그인 세션에서 사용자 식별 (미인증 401 UNAUTHENTICATED)
	 * 2. 한국 날짜 기준 오늘 순공, 적용 목표와 달성 여부 반환
	 */
	@GetMapping("/today")
	public ApiResponse<Day> today(@LoginUser UUID userId) {
		return ApiResponse.ok(focusStatisticsService.today(userId));
	}

	/**
	 * 1. 로그인 세션에서 사용자 식별 (미인증 401 UNAUTHENTICATED)
	 * 2. 시작일·종료일·상세일·표시 월 검증 (날짜 형식 또는 기간 오류 400 VALIDATION_FAILED)
	 * 3. 기간 전체 합계, 일별 목표와 순공, 과목·시간대별 상세 반환
	 */
	@GetMapping
	public ApiResponse<FocusStatisticsResponse> range(
			@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate from,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate to,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate detailDate,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate calendarMonth) {
		return ApiResponse.ok(focusStatisticsService.range(userId, from, to, detailDate, calendarMonth));
	}
}
