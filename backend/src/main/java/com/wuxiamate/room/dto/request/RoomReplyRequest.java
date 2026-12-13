package com.wuxiamate.room.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RoomReplyRequest(@NotBlank @Size(max = 200) String text) {
}
