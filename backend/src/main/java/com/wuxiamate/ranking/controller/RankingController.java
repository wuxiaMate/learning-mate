package com.wuxiamate.ranking.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.ranking.RankingPeriod;
import com.wuxiamate.ranking.dto.response.RankingResponse;
import com.wuxiamate.ranking.service.RankingQueryService;

import lombok.RequiredArgsConstructor;

/** 화산파 내공 순위표와 로그인 사용자 순위 조회 API */
@RestController
@RequestMapping("/api/rankings/hwasan")
@RequiredArgsConstructor
public class RankingController {
	private final RankingQueryService rankingQueryService;

	/**
	 * 1. 로그인 세션에서 사용자 식별 (미인증 401 UNAUTHENTICATED)
	 * 2. 누적 또는 이번 주 선택, 생략 시 누적 적용 (잘못된 기간 값 400 VALIDATION_FAILED)
	 * 3. 최근 집계의 상위 목록과 내 주변 순위, 내 순위 카드 반환
	 */
	@GetMapping
	public ApiResponse<RankingResponse> get(@LoginUser UUID userId,
			@RequestParam(defaultValue = "TOTAL") RankingPeriod period) {
		return ApiResponse.ok(rankingQueryService.get(userId, period));
	}
}
