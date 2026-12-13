# TrainingRecordApiTest.java

[TrainingRecordApiTest.java](../../../backend/src/test/java/com/wuxiamate/focus/TrainingRecordApiTest.java)

TrainingRecordApiTest에서 수련록 조건 검색을 처리한다.

변경된 구현을 아래에 표시했다.

```java

import com.wuxiamate.support.FocusDataApiTestSupport;

class TrainingRecordApiTest extends FocusDataApiTestSupport {
	@Test
	void searchesMatchingDatesBeforeFetchingOnlyTheirMatchingRows() throws Exception {
		var member = user();
		Instant first = Instant.parse("2026-12-01T00:00:00Z");
		for (int day = 0; day < 11; day++) {
			Instant start = first.plusSeconds(day * 86400L);
			var id = session(member, day + 1, "ENDED", start, start.plusSeconds(30));
			jdbcTemplate.update("UPDATE focus_sessions SET title = 'Review' WHERE id = ?", id.toString());
		}
		session(member, 12, "ENDED", first.plusSeconds(600), first.plusSeconds(630));
		String cookie = cookie(member);
		String filters = "year=2026&withoutSubject=true&kind=BREATHING&title=review";
		var dates = get("/api/records/search/dates?" + filters + "&sort=OLDEST", cookie, 200).path("data");
		assertThat(dates.path("totalDays").asInt()).isEqualTo(11);
		assertThat(dates.path("days").size()).isEqualTo(10);
		assertThat(dates.at("/days/0/date").asString()).isEqualTo("2026-12-01");
		var lastPage = get("/api/records/search/dates?" + filters + "&page=1", cookie, 200).path("data");
		assertThat(lastPage.at("/days/0/date").asString()).isEqualTo("2026-12-01");
		var rows = get("/api/records/search?date=2026-12-01&" + filters, cookie, 200).path("data");
		assertThat(rows.size()).isEqualTo(1);
		assertThat(rows.get(0).path("title").asString()).isEqualTo("Review");
		get("/api/records/search?date=2026-11-01&month=12&" + filters, cookie, 400);
	}

	@Test
	void calendarAndDetailUseKoreanDateAndOnlyReturnOwnedEndedRecords() throws Exception {
		var member = user();
		var other = user();
```
