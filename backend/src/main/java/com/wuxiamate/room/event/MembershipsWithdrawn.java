package com.wuxiamate.room.event;

import java.util.List;
import java.util.UUID;

/** 회원 탈퇴 처리 후 연결을 종료할 대상 */
public record MembershipsWithdrawn(UUID userId, List<UUID> roomIds) {
}
