package com.wuxiamate.focus.dto;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.dto.BaseTimeEntity;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.user.dto.User;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FocusSession extends BaseTimeEntity {

	private UUID id;

	private UUID userId;

	private int roundNo;

	private UUID clientKey;

	private SessionKind kind;

	private String title;

	private UUID planId;
	private UUID subjectId;
	private UUID examId;

	private Integer targetSeconds;

	private SessionPlace placeCode;

	private String clientDeviceId;
	private String clientPlatform;
	private String clientAppVersion;

	private SessionStatus status;

	private SessionState currentState;

	private Instant startedAt;

	private Instant stateChangedAt;

	private Instant lastSeenAt;
	private Instant endedAt;
	private Integer focusSeconds;
	private Integer focusRate;
	private Integer awaySeconds;
	private Integer unknownSeconds;
	private Integer pausedSeconds;
	private Integer awayCount;
	private int pushedPlanCount;
	private String endReason;


	private Instant updatedAt;

	private FocusSession(Instant now) {
		super(now);
		this.id = UuidV7.next();
		this.updatedAt = now;
	}

	public static FocusSession start(User user, int roundNo, UUID clientKey, SessionKind kind, String title,
			Integer targetSeconds, SessionPlace placeCode, UUID clientDeviceId, String clientPlatform,
			String clientAppVersion, Instant startedAt, Instant receivedAt, UUID planId, UUID subjectId, UUID examId) {
		FocusSession session = new FocusSession(receivedAt);
		session.userId = user.getId();
		session.roundNo = roundNo;
		session.clientKey = clientKey;
		session.kind = kind;
		session.title = title;
		session.planId = planId;
		session.subjectId = subjectId;
		session.examId = examId;
		session.targetSeconds = targetSeconds;
		session.placeCode = placeCode;
		session.clientDeviceId = clientDeviceId.toString();
		session.clientPlatform = clientPlatform;
		session.clientAppVersion = clientAppVersion;
		session.status = SessionStatus.ACTIVE;
		session.currentState = SessionState.FOCUS;
		session.startedAt = startedAt.truncatedTo(ChronoUnit.MICROS);
		session.stateChangedAt = session.startedAt;
		session.lastSeenAt = receivedAt;
		return session;
	}
}
