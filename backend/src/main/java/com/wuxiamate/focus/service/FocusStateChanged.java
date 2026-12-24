package com.wuxiamate.focus.service;

import java.util.UUID;

/** 입관, 집중 상태 전환, 출관 후 다른 화면에서 순공을 다시 조회하기 위한 알림 */
public record FocusStateChanged(UUID userId) {
}
