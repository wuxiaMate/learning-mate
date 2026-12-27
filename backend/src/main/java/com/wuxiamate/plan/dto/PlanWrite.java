package com.wuxiamate.plan.dto;

import java.time.Instant;
import java.util.UUID;

/** 계획 저장에 필요한 ID와 UTC 시간 구간 */
public record PlanWrite(UUID id, PlanTemplate template, Instant startsAt, Instant endsAt) {
}
