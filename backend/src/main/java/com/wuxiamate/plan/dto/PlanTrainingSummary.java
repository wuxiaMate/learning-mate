package com.wuxiamate.plan.dto;

import java.util.UUID;

/** 한 계획에서 시작한 수련의 확정 순공 합계와 진행 여부 */
public record PlanTrainingSummary(UUID planId, long actualFocusSeconds, boolean active) {
}
