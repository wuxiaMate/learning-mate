package com.wuxiamate.plan.dto.response;

import java.util.List;
import java.util.UUID;

/** 반복 종료로 숨겨진 날짜별 계획 */
public record PlanSeriesDeleteResponse(List<UUID> deletedPlanIds) {
}
