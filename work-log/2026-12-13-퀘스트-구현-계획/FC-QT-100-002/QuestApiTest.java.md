# QuestApiTest.java · FC-QT-100-002

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestApiTest.java) · [작업 기록](../README.md)

계정과 기기별 조회를 검증한다. 로그인 회원의 일일 퀘스트 4개와 수령 상태 조회에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 계정과 기기별 조회를 검증한다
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
}
```
