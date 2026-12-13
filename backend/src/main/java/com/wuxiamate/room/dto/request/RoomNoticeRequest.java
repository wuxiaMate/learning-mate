package com.wuxiamate.room.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RoomNoticeRequest(@NotBlank @Size(max = 300) String text) {
}
