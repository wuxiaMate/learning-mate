package com.wuxiamate.focus.entity;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import com.wuxiamate.focus.enums.EventReason;
import com.wuxiamate.focus.enums.EventSource;
import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.global.entity.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "session_events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SessionEvent extends BaseTimeEntity {
	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "session_id", nullable = false)
	private FocusSession session;

	@Column(name = "event_id", nullable = false, updatable = false)
	private UUID eventId;

	@Column(nullable = false)
	private int seq;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private EventType type;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private EventSource source;

	@Enumerated(EnumType.STRING)
	@Column(length = 20)
	private EventReason reason;

	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;

	public static SessionEvent start(FocusSession session) {
		SessionEvent event = new SessionEvent();
		event.session = session;
		event.eventId = UUID.randomUUID();
		event.seq = 1;
		event.type = EventType.START;
		event.source = EventSource.USER;
		event.occurredAt = session.getStartedAt();
		return event;
	}
}
