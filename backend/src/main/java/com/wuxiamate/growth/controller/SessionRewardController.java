package com.wuxiamate.growth.controller;

import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.growth.dto.request.SessionRewardPreviewRequest;
import com.wuxiamate.growth.dto.response.SessionRewardPreviewResponse;
import com.wuxiamate.growth.dto.response.SessionRewardResponse;
import com.wuxiamate.growth.service.SessionRewardService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SessionRewardController {
	private final SessionRewardService rewardService;

	/** 1. 결과값으로 내공과 경지 상승을 계산하고 저장 없이 응답
	 *  2. 유효하지 않은 입력은 400 VALIDATION_FAILED
	 */
	@Operation(summary = "수련 결과로 출관 보상 미리보기",
			description = "수련 기록 없이 입력한 결과와 현재 성장 상태로 내공과 경지 상승을 계산합니다.")
	@PostMapping(path = "/growth/rewards/preview", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<SessionRewardPreviewResponse> preview(@Valid @RequestBody SessionRewardPreviewRequest request) {
		return ApiResponse.ok(rewardService.preview(request));
	}

	/** 1. 인증된 사용자의 저장된 수련 보상 응답 반환
	 *  2. 저장된 판정이 없으면 404 SESSION_REWARD_NOT_FOUND
	 */
	@Operation(summary = "저장된 출관 보상 조회")
	@GetMapping("/sessions/{sessionId}/reward")
	public ApiResponse<SessionRewardResponse> get(@Parameter(hidden = true) @LoginUser UUID userId,
			@PathVariable UUID sessionId) {
		return ApiResponse.ok(rewardService.get(userId, sessionId));
	}
}
