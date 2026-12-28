package com.wuxiamate.plan.service;

import java.util.UUID;

import com.wuxiamate.plan.dto.request.PlanSaveRequest;
import com.wuxiamate.plan.dto.response.PlanResponse;

/** 학습 에이전트 커리큘럼이 저장하는 수련 계획 */
public interface PlanService {

	/** 1. 다른 계획과 겹치는지 검사한 뒤 계획 등록 */
	PlanResponse create(UUID userId, PlanSaveRequest body);
}
