package com.wuxiamate.focus.controller;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.focus.dto.request.EditTrainingRecordRequest;
import com.wuxiamate.focus.dto.request.TrainingRecordSearch;
import com.wuxiamate.focus.dto.response.TrainingRecord;
import com.wuxiamate.focus.service.TrainingRecordService;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/records")
@RequiredArgsConstructor
public class TrainingRecordController {
	private final TrainingRecordService service;

	@GetMapping("/{id}")
	public ApiResponse<TrainingRecord.Detail> detail(@LoginUser UUID userId, @PathVariable UUID id) {
		return ApiResponse.ok(service.detail(userId, id));
	}

	@PatchMapping("/{id}")
	public ApiResponse<TrainingRecord> edit(@LoginUser UUID userId, @PathVariable UUID id,
			@Valid @RequestBody EditTrainingRecordRequest request) {
		return ApiResponse.ok(service.edit(userId, id, request));
	}

	@GetMapping("/search/dates")
	public ApiResponse<TrainingRecord.Dates> searchDates(@LoginUser UUID userId,
			@Valid @ModelAttribute TrainingRecordSearch criteria) {
		return ApiResponse.ok(service.searchDates(userId, criteria));
	}

	@GetMapping("/search")
	public ApiResponse<List<TrainingRecord>> search(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate date,
			@Valid @ModelAttribute TrainingRecordSearch criteria) {
		return ApiResponse.ok(service.searchOnDate(userId, date, criteria));
	}

	@GetMapping("/calendar")
	public ApiResponse<List<TrainingRecord.Day>> calendar(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(pattern = "uuuu-MM") YearMonth month) {
		return ApiResponse.ok(service.calendar(userId, month));
	}

	@GetMapping
	public ApiResponse<List<TrainingRecord>> onDate(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate date) {
		return ApiResponse.ok(service.onDate(userId, date));
	}
}
