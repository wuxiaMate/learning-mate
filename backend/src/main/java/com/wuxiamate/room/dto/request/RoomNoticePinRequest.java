package com.wuxiamate.room.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** 공지 고정 상태와 변경 전 버전 */
public record RoomNoticePinRequest(@NotNull Boolean pinned, @NotNull @Min(0) Integer version) {
}
