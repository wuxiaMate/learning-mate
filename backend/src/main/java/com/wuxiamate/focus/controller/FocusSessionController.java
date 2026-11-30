package com.wuxiamate.focus.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.server.ResponseStatusException;

import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.dto.response.StartFocusSessionResponse;
import com.wuxiamate.focus.entity.FocusSession;
import com.wuxiamate.focus.service.FocusSessionService;
import com.wuxiamate.global.constant.SessionConst;
import com.wuxiamate.global.response.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class FocusSessionController {
	
	private final FocusSessionService focusSessionService;
	
	@PostMapping
	public ResponseEntity<ApiResponse<StartFocusSessionResponse>> start(
			@SessionAttribute(name = SessionConst.LOGIN_USER_ID, required = false) Long userId,
			@Valid @RequestBody StartFocusSessionRequest request
	){
		if(userId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
		
		FocusSession session = focusSessionService.start(userId, request);
		
		return ResponseEntity.status(HttpStatus.CREATED)
							.body(ApiResponse.ok(StartFocusSessionResponse.from(session)));
	}
	
	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<Map<String, String>> handleStatusException(ResponseStatusException exception){
		String code = exception.getReason();
		if (code == null) {
			code = exception.getStatusCode().isSameCodeAs(HttpStatus.UNAUTHORIZED)
					? "UNAUTHORIZED"
					: "REQUEST_FAILED";
		}
		
		return ResponseEntity.status(exception.getStatusCode()).body(Map.of("code", code));
	}
	
	
}
