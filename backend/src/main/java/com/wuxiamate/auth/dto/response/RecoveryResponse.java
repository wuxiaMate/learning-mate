package com.wuxiamate.auth.dto.response;

import java.time.Instant;

/**
 * 탈퇴 계정 복구 화면 정보
 * - nickname: 옛 계정의 무호 (복구하면 그대로 돌아옴)
 * - recoverableUntil: 복구 가능 마지막 시각 (탈퇴 신청 시각 + 30일, ISO-8601 UTC)
 */
public record RecoveryResponse(String nickname, Instant recoverableUntil) {
}
