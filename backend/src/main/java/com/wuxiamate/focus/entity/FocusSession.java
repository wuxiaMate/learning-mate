package com.wuxiamate.focus.entity;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.LastModifiedDate;

import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.entity.BaseTimeEntity;
import com.wuxiamate.user.entity.User;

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
@Table(name = "focus_sessions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FocusSession extends BaseTimeEntity {
	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Column(name = "round_no", nullable = false)
	private int roundNo;

	@Column(name = "client_key", nullable = false)
	private UUID clientKey;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12)
	private SessionKind kind;

	@Column(nullable = false, length = 100)
	private String title;

	@Column(name = "target_seconds")
	private Integer targetSeconds;

	@Enumerated(EnumType.STRING)
	@Column(name = "place_code", nullable = false, length = 20)
	private SessionPlace placeCode;

	@Column(name = "client_device_id", nullable = false, length = 36)
	private String clientDeviceId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private SessionStatus status;

	@Enumerated(EnumType.STRING)
	@Column(name = "current_state", nullable = false, length = 10)
	private SessionState currentState;

	@Column(name = "started_at", nullable = false)
	private Instant startedAt;

	@Column(name = "state_changed_at", nullable = false)
	private Instant stateChangedAt;

	@Column(name = "last_seen_at", nullable = false)
	private Instant lastSeenAt;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	public static FocusSession start(User user, int roundNo, UUID clientKey, SessionKind kind, String title,
			Integer targetSeconds, SessionPlace placeCode, UUID clientDeviceId, Instant startedAt, Instant receivedAt) {
		FocusSession session = new FocusSession();
		session.user = user;
		session.roundNo = roundNo;
		session.clientKey = clientKey;
		session.kind = kind;
		session.title = title;
		session.targetSeconds = targetSeconds;
		session.placeCode = placeCode;
		session.clientDeviceId = clientDeviceId.toString();
		session.status = SessionStatus.ACTIVE;
		session.currentState = SessionState.FOCUS;
		session.startedAt = startedAt;
		session.stateChangedAt = startedAt;
		session.lastSeenAt = receivedAt;
		return session;
	}
}
