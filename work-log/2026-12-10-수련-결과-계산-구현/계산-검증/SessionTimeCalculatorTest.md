# SessionTimeCalculatorTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/focus/SessionTimeCalculatorTest.java)

명세의 집중·일시정지와 이탈 예시, 동일 시각 순번, 연결 공백, 초 경계와 조회 시각을 검증한다.

```java
// 수정 또는 추가
package com.wuxiamate.focus;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.wuxiamate.focus.calculator.SessionTimeCalculator;
import com.wuxiamate.focus.calculator.SessionTimeCalculator.Segment;
import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.focus.enums.EventReason;
import com.wuxiamate.focus.enums.EventSource;
import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.focus.enums.SessionState;

class SessionTimeCalculatorTest {
	private static final Instant START = Instant.parse("2026-12-10T14:59:59.750Z");
	private static final UUID SESSION = UUID.randomUUID();

	@Test
	void 일시정지한_30초와_목표_안내를_순공과_구간에서_구분한다() {
		var events = List.of(event(1, EventType.START, 0), event(2, EventType.GOAL_REACHED, 35),
				event(3, EventType.PAUSE, 60), event(4, EventType.FOCUS, 90), event(5, EventType.END, 120));
		var result = SessionTimeCalculator.calculate(events, START.plusSeconds(999));
		assertThat(result.focusSeconds()).isEqualTo(90);
		assertThat(result.pausedSeconds()).isEqualTo(30);
		assertThat(result.segments()).extracting(Segment::state)
				.containsExactly(SessionState.FOCUS, SessionState.PAUSED, SessionState.FOCUS);
		assertThat(result.segments()).extracting(Segment::seconds).containsExactly(60, 30, 30);
	}

	@Test
	void 이탈_구간_수와_이탈_시간을_별도로_계산한다() {
		var events = List.of(event(4, EventType.END, 1_200), event(2, EventType.AWAY, 600),
				event(1, EventType.START, 0), event(3, EventType.FOCUS, 720));
		var result = SessionTimeCalculator.calculate(events, START.plusSeconds(1_200));
		assertThat(result.focusSeconds()).isEqualTo(1_080);
		assertThat(result.awaySeconds()).isEqualTo(120);
		assertThat(result.awayCount()).isEqualTo(1);
	}

	@Test
	void 같은_시각에서는_순번대로_처리하고_종료_뒤_이벤트를_무시한다() {
		var events = List.of(event(5, EventType.FOCUS, 35), event(4, EventType.END, 35),
				event(3, EventType.PAUSE, 10, EventReason.HIDDEN), event(2, EventType.FOCUS, 10),
				event(1, EventType.START, 0));
		var result = SessionTimeCalculator.calculate(events, START.plusSeconds(50));
		assertThat(result.segments()).extracting(Segment::seconds).containsExactly(10, 25);
		assertThat(result.segments().getLast().reason()).isEqualTo(EventReason.HIDDEN);
	}

	@Test
	void 판정_불가와_연결_공백은_순공에_포함하지_않는다() {
		var events = List.of(event(1, EventType.START, 0), event(2, EventType.UNKNOWN, 20, EventReason.OCCLUDED),
				event(3, EventType.PAUSE, 30, EventReason.CONNECTION_GAP), event(4, EventType.FOCUS, 160),
				event(5, EventType.END, 180));
		var result = SessionTimeCalculator.calculate(events, START.plusSeconds(180));
		assertThat(result.focusSeconds()).isEqualTo(40);
		assertThat(result.unknownSeconds()).isEqualTo(10);
		assertThat(result.pausedSeconds()).isEqualTo(130);
		assertThat(result.segments().get(2).reason()).isEqualTo(EventReason.CONNECTION_GAP);
	}

	@Test
	void 경계를_초로_내리고_길이가_없는_상태를_제외한다() {
		var midnight = Instant.parse("2026-12-10T15:00:00Z");
		var pause = SessionEvent.record(SESSION, UUID.randomUUID(), 2, EventType.PAUSE,
				EventSource.USER, null, midnight.plusMillis(200), START);
		var resume = SessionEvent.record(SESSION, UUID.randomUUID(), 3, EventType.FOCUS,
				EventSource.USER, null, midnight.plusMillis(800), START);
		var result = SessionTimeCalculator.calculate(List.of(event(1, EventType.START, 0), pause, resume),
				midnight.plusMillis(2_050));
		assertThat(result.segments()).containsExactly(new Segment(SessionState.FOCUS, null,
				midnight.minusSeconds(1), midnight.plusSeconds(2), 3));
	}

	@Test
	void 진행_중이면_조회_시각을_넘는_이벤트를_계산하지_않는다() {
		var events = List.of(event(1, EventType.START, 0), event(2, EventType.AWAY, 20));
		var result = SessionTimeCalculator.calculate(events, START.plusSeconds(15));
		assertThat(result.focusSeconds()).isEqualTo(15);
		assertThat(result.awayCount()).isZero();
		assertThat(SessionTimeCalculator.calculate(events, START.minusSeconds(1)).segments()).isEmpty();
		assertThat(SessionTimeCalculator.hasConnectionGap(START, START.plusSeconds(120))).isFalse();
		assertThat(SessionTimeCalculator.hasConnectionGap(START, START.plusSeconds(120).plusMillis(1))).isTrue();
	}

	private SessionEvent event(int seq, EventType type, int seconds) {
		return event(seq, type, seconds, null);
	}

	private SessionEvent event(int seq, EventType type, int seconds, EventReason reason) {
		return SessionEvent.record(SESSION, UUID.randomUUID(), seq, type, EventSource.USER, reason,
				START.plusSeconds(seconds), START);
	}
}
```
