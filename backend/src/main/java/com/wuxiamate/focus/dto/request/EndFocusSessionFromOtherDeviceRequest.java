package com.wuxiamate.focus.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record EndFocusSessionFromOtherDeviceRequest(@NotNull UUID clientDeviceId) {
}
