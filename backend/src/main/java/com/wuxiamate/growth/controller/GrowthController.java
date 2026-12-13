package com.wuxiamate.growth.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.growth.service.GrowthService;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class GrowthController {
	private final GrowthService growth;

	@GetMapping("/api/growth")
	public ApiResponse<GrowthService.Summary> summary(@LoginUser UUID userId) {
		return ApiResponse.ok(growth.summary(userId));
	}
}
