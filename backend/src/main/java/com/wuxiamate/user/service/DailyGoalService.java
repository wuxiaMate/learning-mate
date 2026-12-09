package com.wuxiamate.user.service;

import java.util.List;
import java.util.UUID;

import com.wuxiamate.user.dto.response.DailyGoalResponse;

public interface DailyGoalService {

	List<DailyGoalResponse> getHistory(UUID userId);

	DailyGoalResponse saveToday(UUID userId, short goalMinutes);
}
