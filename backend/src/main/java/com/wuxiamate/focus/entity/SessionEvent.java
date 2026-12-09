package com.wuxiamate.focus.entity;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.focus.enums.EventReason;
import com.wuxiamate.focus.enums.EventSource;
import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.global.entity.BaseTimeEntity;
import com.wuxiamate.global.persistence.UuidV7;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SessionEvent extends BaseTimeEntity {

	private UUID id;

	private UUID sessionId;

	private UUID eventId;

	private int seq;

	private EventType type;

	private EventSource source;

	private EventReason reason;

	private Instant occurredAt;

	private SessionEvent(Instant now) {
		super(now);
		this.id = UuidV7.next();
	}

	public static SessionEvent start(FocusSession session) {
		SessionEvent event = new SessionEvent(session.getCreatedAt());
		event.sessionId = session.getId();
		event.eventId = UUID.randomUUID();
		event.seq = 1;
		event.type = EventType.START;
		event.source = EventSource.USER;
		event.occurredAt = session.getStartedAt();
		return event;
	}
}
