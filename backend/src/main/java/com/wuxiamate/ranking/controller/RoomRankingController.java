package com.wuxiamate.ranking.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.ranking.RankingPeriod;
import com.wuxiamate.ranking.dto.response.RankingResponse;
import com.wuxiamate.ranking.service.RankingQueryService;

import lombok.RequiredArgsConstructor;

/** 합동 수련방 멤버끼리의 내공 순위표 조회 API */
@RestController
@RequestMapping("/api/rooms/{roomId}/rankings")
@RequiredArgsConstructor
public class RoomRankingController {
	private final RankingQueryService rankingQueryService;

	/**
	 * 1. 로그인 세션에서 사용자 식별 (미인증 401 UNAUTHENTICATED)
	 * 2. 누적 또는 이번 주 선택, 생략 시 누적 적용 (잘못된 기간 값 400 VALIDATION_FAILED)
	 * 3. 방 멤버가 아니거나 없는 방이면 404 NOT_FOUND
	 * 4. 최근 집계에서 방 멤버끼리 다시 매긴 순위 목록과 내 순위 카드 반환
	 */
	@GetMapping
	public ApiResponse<RankingResponse> get(@LoginUser UUID userId, @PathVariable UUID roomId,
			@RequestParam(defaultValue = "TOTAL") RankingPeriod period) {
		return ApiResponse.ok(rankingQueryService.getRoom(roomId, userId, period));
	}
}
