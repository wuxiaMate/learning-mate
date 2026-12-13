package com.wuxiamate.room.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 공지에 달 답글 본문 */
public record RoomReplyRequest(@NotBlank @Size(max = 200) String text) {
}
