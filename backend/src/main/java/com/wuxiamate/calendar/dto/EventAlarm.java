package com.wuxiamate.calendar.dto;

import java.time.Instant;
import java.util.UUID;

/** 곧 시작해 알림을 보낼 일정 */
public record EventAlarm(UUID id, UUID userId, String title, Instant startsAt) {
}
