package com.wuxiamate.room.event;

import java.util.List;
import java.util.UUID;

public record MembershipsWithdrawn(UUID userId, List<UUID> roomIds) {
}
