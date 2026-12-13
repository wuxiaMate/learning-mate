package com.wuxiamate.room.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record RoomHostTransferRequest(@NotNull UUID memberId, @NotNull @Min(0) Integer version) {
}
