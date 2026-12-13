# TrainingRecordApiTest.java

[TrainingRecordApiTest.java](../../../backend/src/test/java/com/wuxiamate/focus/TrainingRecordApiTest.java)

TrainingRecordApiTest에서 수련록 서버 상세와 기록 보존을 처리한다.

변경된 구현을 아래에 표시했다.

```java
package com.wuxiamate.focus;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.wuxiamate.support.FocusDataApiTestSupport;

class TrainingRecordApiTest extends FocusDataApiTestSupport {
	@Test
	void calendarAndDetailUseKoreanDateAndOnlyReturnOwnedEndedRecords() throws Exception {
		var member = user();
		var other = user();
		var before = Instant.parse("2026-12-01T14:59:00Z");
		var midnight = before.plusSeconds(60);
		session(member, 1, "ENDED", before, midnight);
		var id = session(member, 2, "ENDED", midnight, midnight.plusSeconds(42));
		session(member, 3, "ACTIVE", midnight, null);
		session(other, 1, "ENDED", midnight, midnight.plusSeconds(20));
		segment(id, 1, "FOCUS", midnight, midnight.plusSeconds(42));
		jdbcTemplate.update("UPDATE focus_sessions SET end_reason = 'CONNECTION_LOST' WHERE id = ?", id.toString());
		String cookie = cookie(member);

		var calendar = get("/api/records/calendar?month=2026-12", cookie, 200).path("data");
		assertThat(calendar.size()).isEqualTo(2);
		assertThat(calendar.get(1).path("date").asString()).isEqualTo("2026-12-02");
		assertThat(calendar.get(1).path("sessionCount").asInt()).isEqualTo(1);
		assertThat(calendar.get(1).path("focusSeconds").asLong()).isEqualTo(42);
		var rows = get("/api/records?date=2026-12-02", cookie, 200).path("data");
		assertThat(rows.size()).isEqualTo(1);
		assertThat(rows.get(0).path("id").asString()).isEqualTo(id.toString());
		assertThat(rows.get(0).path("subjectId").isNull()).isTrue();

		var detail = get("/api/records/" + id, cookie, 200).path("data");
		assertThat(detail.at("/record/endReason").asString()).isEqualTo("CONNECTION_LOST");
		assertThat(detail.at("/segments/0/seconds").asInt()).isEqualTo(42);
		get("/api/records/" + id, cookie(other), 404);
		get("/api/records/calendar?month=2026-12", null, 401);
	}
}
```
