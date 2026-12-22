package com.wuxiamate.qualification.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.qualification.dto.response.QualificationScheduleResponse;
import com.wuxiamate.qualification.service.QualificationScheduleService;

import lombok.RequiredArgsConstructor;

/** 국가자격 시험일정 API */
@RestController
@RequestMapping("/api/qualifications")
@RequiredArgsConstructor
public class QualificationController {

	private final QualificationScheduleService qualificationScheduleService;

	// ------------------------------------------------------------
	// 1. 시험일정 검색
	// ------------------------------------------------------------

	/**
	 * 종목·연도별 시험일정 검색
	 * 1. 로그인 세션 확인 (미로그인 401 UNAUTHENTICATED)
	 * 2. 검색어 또는 연도가 없거나 형식이 틀리면 400 VALIDATION_FAILED
	 * 3. 회차별 필기·실기 일정을 200으로 반환 (지원하지 않는 종목이나 일정 없는 연도는 빈 목록)
	 * 4. 보여 줄 일정 없이 큐넷 조회가 실패하면 502 PUBLIC_DATA_UNAVAILABLE
	 */
	@GetMapping("/exam-schedules")
	public ApiResponse<List<QualificationScheduleResponse>> examSchedules(@LoginUser UUID userId,
			@RequestParam String keyword, @RequestParam int year) {
		return ApiResponse.ok(qualificationScheduleService.search(keyword, year));
	}
}
