# QuestApiTest.java · FC-QT-100-003

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestApiTest.java) · [작업 기록](../README.md)

주중 재조회와 주간 전환 시점의 응답을 검증한다. 첫 주 가입일을 반영한 주간 15개 조회와 상태 배치에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.wuxiamate.support.FocusDataApiTestSupport;

class QuestApiTest extends FocusDataApiTestSupport {
	private final Instant monday = Instant.parse("2026-12-06T15:00:00Z");

	@Test
	void servesOnlyMyFourQuestsAcrossDevices() throws Exception {
		testClock.set(monday);
		var owner = user();
		var start = monday.plusSeconds(3600);
		testClock.set(start.plusSeconds(5400));
		var id = session(owner, 1, "ENDED", start, testClock.instant());
		jdbcTemplate.update("UPDATE focus_sessions SET note='비공개' WHERE id=?", id.toString());
		get("/api/quests", null, 401);
		var first = get("/api/quests", cookie(owner), 200).path("data").path("daily");
		assertThat(first).isEqualTo(get("/api/quests", cookie(owner), 200).path("data").path("daily"));
		assertThat(first.toString()).doesNotContain("비공개");
		assertThat(first.path("periodStart").asString()).isEqualTo("2026-12-07");
		assertThat(first.path("candidateCount").asInt()).isEqualTo(7);
		assertThat(first.path("quests").size()).isEqualTo(4);
		assertThat(first.toString()).contains("CLAIMABLE");
		var other = get("/api/quests?userId=" + owner.getId(), cookie(user()), 200);
		assertThat(other.path("data").path("daily").toString()).doesNotContain("CLAIMABLE");
	}
// 수정 · 주중 재조회와 주간 전환 시점의 응답을 검증한다

	@Test
	void keepsFirstWeekPoolUntilNextMonday() throws Exception {
		for (int day : new int[]{0, 3, 6}) {
			testClock.set(monday.plusSeconds(day * 86400));
			String session = cookie(user());
			var initial = get("/api/quests", session, 200).path("data").path("weekly");
			assertThat(initial.path("candidateCount").asInt()).isEqualTo(day == 0 ? 40 : day == 3 ? 36 : 32);
			assertThat(initial.path("quests").size()).isEqualTo(15);
			assertThat(initial.path("daysLeft").asInt()).isEqualTo(7 - day);
			testClock.set(monday.plusSeconds(604799));
			var sunday = get("/api/quests", session, 200).path("data").path("weekly");
			assertThat(sunday.path("quests")).isEqualTo(initial.path("quests"));
			assertThat(sunday.path("daysLeft").asInt()).isEqualTo(1);
			testClock.set(monday.plusSeconds(604800));
			var next = get("/api/quests", session, 200).path("data").path("weekly");
			assertThat(next.path("candidateCount").asInt()).isEqualTo(40);
			assertThat(next.path("periodStart").asString()).isEqualTo("2026-12-14");
		}
	}
}
```
