package com.wuxiamate.room.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** 방장 위임 대상과 요청 시점의 버전 */
public record RoomHostTransferRequest(@NotNull UUID memberId, @NotNull @Min(0) Integer version) {
}
