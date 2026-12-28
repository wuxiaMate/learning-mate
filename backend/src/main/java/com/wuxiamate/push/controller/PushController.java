package com.wuxiamate.push.controller;

import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.push.dto.PushSubscription;
import com.wuxiamate.push.dto.request.PushUnsubscribeRequest;
import com.wuxiamate.push.dto.response.PushKeyResponse;
import com.wuxiamate.push.service.PushService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 로그인 사용자의 기기별 일정 알림 API */
@RestController
@RequestMapping("/api/push")
@RequiredArgsConstructor
public class PushController {

	private final PushService pushService;

	/** 1. 브라우저 등록에 필요한 공개 키 반환, 알림을 쓸 수 없는 서버면 null */
	@GetMapping("/key")
	public ApiResponse<PushKeyResponse> key(@LoginUser UUID userId) {
		return ApiResponse.ok(new PushKeyResponse(pushService.publicKey()));
	}

	/** 1. 이 기기의 알림을 켜고 204 반환 (허용하지 않는 주소는 400 VALIDATION_FAILED) */
	@PutMapping(path = "/subscription", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<Void> subscribe(@LoginUser UUID userId, @Valid @RequestBody PushSubscription body) {
		pushService.subscribe(userId, body);
		return ResponseEntity.noContent().build();
	}

	/** 1. 이 기기의 알림을 끄고 204 반환 */
	@DeleteMapping(path = "/subscription", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<Void> unsubscribe(@LoginUser UUID userId, @Valid @RequestBody PushUnsubscribeRequest body) {
		pushService.unsubscribe(userId, body.endpoint());
		return ResponseEntity.noContent().build();
	}
}
