package com.wuxiamate.quest.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.quest.dto.response.QuestBoard;
import com.wuxiamate.quest.service.QuestService;

import com.wuxiamate.quest.dto.request.ClaimRequest;
import com.wuxiamate.quest.dto.response.ClaimResult;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/quests")
@RequiredArgsConstructor
public class QuestController {
	private final QuestService service;

	@GetMapping
	public ApiResponse<QuestBoard> board(@LoginUser UUID userId) {
		return ApiResponse.ok(service.board(userId));
	}

	@PostMapping("/{code}/claim")
	public ApiResponse<ClaimResult> claim(@LoginUser UUID userId, @PathVariable String code,
			@Valid @RequestBody ClaimRequest request) {
		return ApiResponse.ok(service.claim(userId, code, request));
	}
}
