package com.wuxiamate.focus.dto.request;

import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record EndFocusSessionRequest(@NotNull UUID clientDeviceId, @NotNull OffsetDateTime endedAt) {
}
