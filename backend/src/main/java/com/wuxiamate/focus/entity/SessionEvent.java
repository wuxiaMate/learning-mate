package com.wuxiamate.focus.entity;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.focus.enums.SessionMode;
import com.wuxiamate.focus.enums.UnknownReason;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name="session_events")
@Getter
@NoArgsConstructor(access=AccessLevel.PROTECTED)
public class SessionEvent {
	@Id
	@GeneratedValue(strategy=GenerationType.IDENTITY)
	private Long id;
	
	@ManyToOne(fetch = FetchType.LAZY, optional=false)
	@JoinColumn(name = "session_id", nullable=false)
	private FocusSession session;
	
	@Column(name = "event_id", nullable=false, unique = true, updatable=false)
	private UUID eventId;
	
	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;
	
	@Enumerated(EnumType.STRING)
	@Column(length = 20)
	private UnknownReason reason;
	
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private EventType type;
	
	@Enumerated(EnumType.STRING)
	@Column(length = 10)
	private SessionMode mode;
	
	private SessionEvent(FocusSession session, UUID eventId, EventType type, Instant occurredAt) {
        this.session = session;
        this.eventId = eventId;
        this.type = type;
        this.occurredAt = occurredAt;
    }
	
	public static SessionEvent start(FocusSession session) {
		return new SessionEvent(session, UUID.randomUUID(), EventType.START, session.getStartedAt());
	}
}
