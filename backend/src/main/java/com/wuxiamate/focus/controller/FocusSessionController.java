package com.wuxiamate.focus.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.focus.dto.request.EndFocusSessionFromOtherDeviceRequest;
import com.wuxiamate.focus.dto.request.EndFocusSessionRequest;
import com.wuxiamate.focus.dto.request.SessionEventsRequest;
import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.dto.response.AutoEndedFocusSessionResponse;
import com.wuxiamate.focus.dto.response.EndFocusSessionResponse;
import com.wuxiamate.focus.dto.response.StartFocusSessionResponse;
import com.wuxiamate.focus.service.FocusSessionService;
import com.wuxiamate.focus.service.FocusSessionService.StartResult;
import com.wuxiamate.focus.service.SessionEndService;
import com.wuxiamate.focus.service.SessionEventService;
import com.wuxiamate.focus.service.SessionEventService.Result;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.growth.service.SessionRewardService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class FocusSessionController {
	private final FocusSessionService focusSessionService;
	private final SessionEventService sessionEventService;
	private final SessionEndService sessionEndService;
	private final SessionRewardService sessionRewardService;

	@PostMapping(value = "/{sessionId}/end", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<EndFocusSessionResponse> end(@LoginUser UUID userId, @PathVariable("sessionId") UUID sessionId,
			@Valid @RequestBody EndFocusSessionRequest request) {
		return ApiResponse.ok(sessionEndService.end(userId, sessionId, request));
	}

	@PostMapping(value = "/{sessionId}/end-from-other-device", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<EndFocusSessionResponse> endFromOtherDevice(@LoginUser UUID userId,
			@PathVariable("sessionId") UUID sessionId, @Valid @RequestBody EndFocusSessionFromOtherDeviceRequest request) {
		return ApiResponse.ok(sessionEndService.endFromOtherDevice(userId, sessionId, request.clientDeviceId()));
	}

	@PostMapping(value = "/{sessionId}/events", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<Result> events(@LoginUser UUID userId, @PathVariable("sessionId") UUID sessionId,
			@Valid @RequestBody SessionEventsRequest request) {
		return ApiResponse.ok(sessionEventService.record(userId, sessionId, request));
	}

	@GetMapping("/active")
	public ApiResponse<StartFocusSessionResponse> active(
			@LoginUser UUID userId, @RequestParam("clientDeviceId") UUID clientDeviceId) {
		return ApiResponse.ok(focusSessionService.active(userId, clientDeviceId)
				.map(StartFocusSessionResponse::fromActive).orElse(null));
	}

	@GetMapping("/{sessionId}/recovery-result")
	public ApiResponse<AutoEndedFocusSessionResponse> recoveryResult(
			@LoginUser UUID userId, @PathVariable("sessionId") UUID sessionId) {
		var session = focusSessionService.autoEnded(userId, sessionId);
		return ApiResponse.ok(AutoEndedFocusSessionResponse.from(session,
				sessionRewardService.find(userId, sessionId).orElse(null)));
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<StartFocusSessionResponse>> start(
			@LoginUser UUID userId, @Valid @RequestBody StartFocusSessionRequest request) {
		StartResult result = focusSessionService.start(userId, request);
		HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
		return ResponseEntity.status(status).body(ApiResponse.ok(StartFocusSessionResponse.from(result.session())));
	}
}
