package com.wuxiamate.push.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 브라우저가 발급한 푸시 주소와 암호화 키 */
public record PushSubscription(
		@NotBlank @Size(max = 2048) String endpoint,
		@NotBlank @Size(max = 100) String p256dh,
		@NotBlank @Size(max = 40) String auth) {
}
