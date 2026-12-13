# QuestApiTest.java · 선언부-주석

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestApiTest.java) · [작업 기록](../README.md)

회원·기간별 조회 응답 검증 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.wuxiamate.support.FocusDataApiTestSupport;

// 수정 · 회원·기간별 조회 응답 검증 역할을 선언에 명시했다
/** 회원·기간별 조회 응답 검증 */
class QuestApiTest extends FocusDataApiTestSupport {
	private final Instant monday = Instant.parse("2026-12-06T15:00:00Z");

	// ------------------------------------------------------------
	// 1. 일일과 주간 조회
	// ------------------------------------------------------------

	/**
	 * 1. 본인 두 세션의 동일 목록과 메모 비공개 검증
	 * 2. 미인증과 다른 회원의 진행도 접근 차단 확인
	 */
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

	/** 1. 가입일부터 일요일까지 추첨 유지 후 다음 월요일 후보 초기화 검사 */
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
