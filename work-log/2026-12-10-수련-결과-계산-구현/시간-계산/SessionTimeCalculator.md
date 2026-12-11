# SessionTimeCalculator.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/calculator/SessionTimeCalculator.java)

이벤트를 발생 시각·순번으로 정렬하고 상태 구간과 순공·이탈·판정 불가·일시정지 합계를 계산한다. 구간 경계를 초로 내리고 목표 달성 이벤트로 구간을 나누지 않는다.

```java
// 수정 또는 추가
package com.wuxiamate.focus.calculator;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;

import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.focus.enums.EventReason;
import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.focus.enums.SessionState;

/** 원본 이벤트에서 수련의 시간 구간과 상태별 합계를 계산한다. */
public final class SessionTimeCalculator {
	public static final int VERSION = 1;
	private static final long CONNECTION_GAP_SECONDS = 120;
	private static final Comparator<SessionEvent> EVENT_ORDER = Comparator.comparing(SessionEvent::getOccurredAt)
			.thenComparingInt(SessionEvent::getSeq);

	private SessionTimeCalculator() {
	}

	public record Segment(SessionState state, EventReason reason, Instant startedAt, Instant endedAt, int seconds) {
	}

	public record Result(List<Segment> segments, int focusSeconds, int awaySeconds, int unknownSeconds,
			int pausedSeconds, int awayCount) {
	}

	public static boolean hasConnectionGap(Instant lastSeenAt, Instant now) {
		return now.isAfter(lastSeenAt.plusSeconds(CONNECTION_GAP_SECONDS));
	}

	public static Result calculate(List<SessionEvent> events, Instant until) {
		List<Segment> segments = new ArrayList<>();
		List<SessionEvent> ordered = events.stream().sorted(EVENT_ORDER).toList();
		SessionState state = null;
		EventReason reason = null;
		Instant startedAt = null;
		for (SessionEvent event : ordered) {
			Instant occurredAt = event.getOccurredAt();
			if (occurredAt.isAfter(until)) {
				break;
			}
			if (event.getType() == EventType.END) {
				until = occurredAt;
				break;
			}

			SessionState next = switch (event.getType()) {
				case START, FOCUS -> SessionState.FOCUS;
				case AWAY -> SessionState.AWAY;
				case UNKNOWN -> SessionState.UNKNOWN;
				case PAUSE -> SessionState.PAUSED;
				case GOAL_REACHED, END -> null;
			};
			if (next == null || (next == state && event.getReason() == reason)) {
				continue;
			}
			if (state != null) {
				append(segments, state, reason, startedAt, occurredAt);
			}
			state = next;
			reason = event.getReason();
			startedAt = occurredAt;
		}

		if (state != null) {
			append(segments, state, reason, startedAt, until);
		}
		var totals = new EnumMap<SessionState, Integer>(SessionState.class);
		int awayCount = 0;
		for (Segment segment : segments) {
			totals.merge(segment.state(), segment.seconds(), Math::addExact);
			if (segment.state() == SessionState.AWAY) {
				awayCount++;
			}
		}
		return new Result(List.copyOf(segments), totals.getOrDefault(SessionState.FOCUS, 0),
				totals.getOrDefault(SessionState.AWAY, 0), totals.getOrDefault(SessionState.UNKNOWN, 0),
				totals.getOrDefault(SessionState.PAUSED, 0), awayCount);
	}

	private static void append(List<Segment> segments, SessionState state, EventReason reason, Instant start, Instant end) {
		Instant from = start.truncatedTo(ChronoUnit.SECONDS);
		Instant to = end.truncatedTo(ChronoUnit.SECONDS);
		if (!from.isBefore(to)) {
			return;
		}

		if (!segments.isEmpty()) {
			Segment previous = segments.getLast();
			if (previous.endedAt().equals(from) && previous.state() == state && previous.reason() == reason) {
				from = segments.removeLast().startedAt();
			}
		}
		int seconds = Math.toIntExact(to.getEpochSecond() - from.getEpochSecond());
		segments.add(new Segment(state, reason, from, to, seconds));
	}
}
```
