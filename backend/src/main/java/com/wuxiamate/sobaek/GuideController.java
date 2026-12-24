package com.wuxiamate.sobaek;

import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 로그인한 사용자의 소백 도움말 요청을 처리한다. */
@RestController
@RequestMapping("/api/sobaek")
@RequiredArgsConstructor
public class GuideController {

	private final GuideClient guide;
	private final GuideLimiter guideLimiter;

	/**
	 * 소백에게 묻기
	 * 1. 로그인 사용자당 1분 10회까지 허용, 넘으면 429 TOO_MANY_REQUESTS
	 * 2. 현재 발화와 선택적 직전 발화로 받은 개인 화면의 답변을 캐시 없이 반환
	 */
	@PostMapping("/guide")
	public ResponseEntity<ApiResponse<GuideClient.Answer>> ask(
			@LoginUser UUID userId, @Valid @RequestBody Prompt prompt) {
		guideLimiter.consume(userId);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(guide.ask(userId, prompt)));
	}

	public record Prompt(@NotBlank @Size(max = 500) String question,
			@Size(max = 500) String previousQuestion, @Size(max = 32) String panel,
			@Size(max = 32) String previousPanel, UUID roomId) {
	}
}
