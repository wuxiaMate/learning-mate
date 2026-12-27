package com.wuxiamate.calendar.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.calendar.dto.request.EventSaveRequest;
import com.wuxiamate.calendar.dto.response.EventResponse;
import com.wuxiamate.calendar.enums.EventScope;
import com.wuxiamate.calendar.service.CalendarEventService;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 로그인 사용자의 달력 일정 API */
@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class CalendarEventController {

	private final CalendarEventService calendarEventService;

	/** 1. 한국 날짜 범위와 겹치는 내 일정 목록을 200으로 반환 */
	@GetMapping
	public ResponseEntity<ApiResponse<List<EventResponse>>> list(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate from,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(calendarEventService.list(userId, from, to)));
	}

	/** 1. 일정 저장 후 201 반환, 반복 일정은 첫 일정 반환 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<EventResponse>> create(@LoginUser UUID userId,
			@Valid @RequestBody EventSaveRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.ok(calendarEventService.create(userId, body)));
	}

	/** 1. 고른 일정 또는 이후 반복까지 수정해 200 반환 (버전 불일치 409 CONCURRENT_MODIFICATION) */
	@PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<EventResponse> update(@LoginUser UUID userId, @PathVariable UUID id,
			@RequestParam(defaultValue = "ONE") EventScope scope, @Valid @RequestBody EventSaveRequest body) {
		return ApiResponse.ok(calendarEventService.update(userId, id, scope, body));
	}

	/** 1. 고른 일정 또는 이후 반복까지 삭제하고 204 반환 */
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@LoginUser UUID userId, @PathVariable UUID id,
			@RequestParam(defaultValue = "ONE") EventScope scope, @RequestParam int version) {
		calendarEventService.delete(userId, id, scope, version);
		return ResponseEntity.noContent().build();
	}
}
