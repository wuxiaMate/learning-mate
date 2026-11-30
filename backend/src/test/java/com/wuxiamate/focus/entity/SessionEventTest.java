package com.wuxiamate.focus.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.focus.enums.SessionMode;
import com.wuxiamate.user.entity.User;

class SessionEventTest {

    @Test
    void startCreatesEventWithSessionStartTime() {
        Instant startedAt = Instant.parse("2026-11-30T05:00:00Z");
        FocusSession session = FocusSession.start(
                mock(User.class),
                SessionMode.MANUAL,
                "정규화 개념 정리",
                startedAt
        );

        SessionEvent event = SessionEvent.start(session);

        assertSame(session, event.getSession());
        assertEquals(EventType.START, event.getType());
        assertEquals(startedAt, event.getOccurredAt());
        assertNotNull(event.getEventId());
        assertNull(event.getReason());
        assertNull(event.getMode());
    }
}