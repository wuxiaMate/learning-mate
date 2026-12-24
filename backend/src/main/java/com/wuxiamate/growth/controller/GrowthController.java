package com.wuxiamate.growth.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.growth.dto.request.AppearanceRequest;
import com.wuxiamate.growth.dto.response.InnerPowerHistory;
import com.wuxiamate.growth.service.GrowthService;
import com.wuxiamate.growth.service.InnerPowerHistoryService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 로그인 회원의 성장 상태 조회와 인물 외형 변경 */
@RestController
@RequiredArgsConstructor
public class GrowthController {
	private final GrowthService growthService;
	private final InnerPowerHistoryService innerPowerHistoryService;

	/** 1. 로그인 회원의 잔액·당일 지급 합계·입문 일수·연속 수련일·오늘 절기 조회, 미인증 시 UNAUTHENTICATED */
	@GetMapping("/api/growth")
	public ApiResponse<GrowthService.Summary> summary(@LoginUser UUID userId) {
		return ApiResponse.ok(growthService.summary(userId));
	}

	/**
	 * 1. 로그인 회원의 내공 획득 내역을 최신순 20건씩 조회, 미인증 시 UNAUTHENTICATED
	 * 2. before에는 이전 응답의 next 전달, 형식이 틀리면 400 VALIDATION_FAILED
	 */
	@GetMapping("/api/growth/history")
	public ApiResponse<InnerPowerHistory> history(@LoginUser UUID userId, @RequestParam(required = false) String before) {
		return ApiResponse.ok(innerPowerHistoryService.find(userId, before));
	}

	/**
	 * PATCH /api/growth/appearance: 인물 외형 변경
	 * 1. 로그인 세션에서 사용자 ID 주입 (세션 없으면 401 UNAUTHENTICATED)
	 * 2. 경지 코드 검증 (누락·목록에 없는 값이면 400 VALIDATION_FAILED)
	 * 3. 현재 경지까지의 외형만 저장 (더 높은 경지면 409 APPEARANCE_LOCKED)
	 * 4. 200 응답에 변경된 성장 상태 반환
	 */
	@PatchMapping("/api/growth/appearance")
	public ApiResponse<GrowthService.Summary> changeAppearance(@LoginUser UUID userId,
			@Valid @RequestBody AppearanceRequest body) {
		return ApiResponse.ok(growthService.changeAppearance(userId, body.appearance()));
	}
}
