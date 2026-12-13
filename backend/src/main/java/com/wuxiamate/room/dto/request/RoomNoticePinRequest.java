package com.wuxiamate.room.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record RoomNoticePinRequest(@NotNull Boolean pinned, @NotNull @Min(0) Integer version) {
}
