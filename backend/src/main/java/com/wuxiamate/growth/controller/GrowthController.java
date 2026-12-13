package com.wuxiamate.growth.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.growth.service.GrowthService;

import lombok.RequiredArgsConstructor;

/** 로그인 회원의 성장 상태 조회 */
@RestController
@RequiredArgsConstructor
public class GrowthController {
	private final GrowthService growthService;

	/** 1. 로그인 회원의 잔액과 당일 지급 합계 조회, 미인증 시 UNAUTHENTICATED */
	@GetMapping("/api/growth")
	public ApiResponse<GrowthService.Summary> summary(@LoginUser UUID userId) {
		return ApiResponse.ok(growthService.summary(userId));
	}
}
