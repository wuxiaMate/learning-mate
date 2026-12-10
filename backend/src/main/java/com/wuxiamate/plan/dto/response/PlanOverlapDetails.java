package com.wuxiamate.plan.dto.response;

import java.time.Instant;
import java.util.UUID;

/** 겹침 안내에 사용하는 기존 계획의 이름과 시간 */
public record PlanOverlapDetails(UUID id, String title, Instant startsAt, Instant endsAt) {
}
