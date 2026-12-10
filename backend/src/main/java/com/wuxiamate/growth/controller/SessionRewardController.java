package com.wuxiamate.growth.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.growth.dto.response.SessionRewardResponse;
import com.wuxiamate.growth.service.SessionRewardService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class SessionRewardController {
	private final SessionRewardService rewardService;

	/** 1. 인증된 사용자의 저장된 수련 보상 응답 반환
	 *  2. 저장된 판정이 없으면 404 SESSION_REWARD_NOT_FOUND
	 */
	@GetMapping("/{sessionId}/reward")
	public ApiResponse<SessionRewardResponse> get(@LoginUser UUID userId, @PathVariable UUID sessionId) {
		return ApiResponse.ok(rewardService.get(userId, sessionId));
	}
}
