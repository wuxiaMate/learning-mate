package com.wuxiamate.push.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 알림을 끌 기기의 푸시 주소 */
public record PushUnsubscribeRequest(@NotBlank @Size(max = 2048) String endpoint) {
}
