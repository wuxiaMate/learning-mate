package com.wuxiamate.focus;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.wuxiamate.support.FocusDataApiTestSupport;

/** 회원별 종료 회차의 조회와 수정 권한 검증 */
class TrainingRecordApiTest extends FocusDataApiTestSupport {
	/** 1. 본인 회차의 이름 변경과 순공 불변 및 타인 요청 거부 확인 */
	@Test
	void editsOnlyOwnedRecordMetadataAndPreservesFocus() throws Exception {
		var member = user();
		var other = user();
		var start = Instant.parse("2026-12-01T00:00:00Z");
		var id = session(member, 1, "ENDED", start, start.plusSeconds(42));
		String path = "/api/records/" + id;
		String body = """
				{"title":"  새 이름  ","subjectId":null,"examId":null,"focusSeconds":999}
				""";
		assertThat(patch(path, cookie(other), body)).isEqualTo(404);
		String cookie = cookie(member);
		assertThat(patch(path, cookie, body)).isEqualTo(200);
		var detail = get(path, cookie, 200).path("data").path("record");
		assertThat(detail.path("title").asString()).isEqualTo("새 이름");
		assertThat(detail.path("focusSeconds").asInt()).isEqualTo(42);
	}

	/** 1. 로그인 쿠키와 수정 본문 전송 후 HTTP 상태 반환 */
	private int patch(String path, String cookie, String body) throws Exception {
		URI address = uri(path);
		var request = HttpRequest.newBuilder(address).header("Cookie", cookie)
				.header("Content-Type", "application/json")
				.method("PATCH", HttpRequest.BodyPublishers.ofString(body)).build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
	}

	/** 1. 조건에 맞는 날짜 목록과 선택한 날짜의 필터 적용 결과 비교 */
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

	/** 1. 한국 날짜 경계와 본인 종료 회차의 상세 조회 범위 검증 */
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

	/**
	 * 1. 짧은 회차의 메모 작성·수정 및 미전송 시 원본 보존 확인
	 * 2. 타인·진행 중 회차의 404와 길이 초과 요청의 400 검증
	 * 3. 새 로그인 세션에서 재조회 후 공백 삭제와 순공·내공 불변 확인
	 */
	@Test
	void editsAndClearsOneNoteWithoutChangingFocusOrReward() throws Exception {
		var member = user();
		var start = Instant.parse("2026-12-01T00:00:00Z");
		var id = session(member, 1, "ENDED", start, start.plusSeconds(42));
		var active = session(member, 2, "ACTIVE", start.plusSeconds(50), null);
		String path = "/api/records/" + id;
		String cookie = cookie(member);
		String edit = "{\"title\":\"기록\",\"note\":\"%s\"}";
		assertThat(patch(path, cookie(user()), edit.formatted("타인"))).isEqualTo(404);
		assertThat(patch("/api/records/" + active, cookie, edit.formatted("진행"))).isEqualTo(404);
		assertThat(patch(path, cookie, edit.formatted("첫 메모"))).isEqualTo(200);
		assertThat(patch(path, cookie, edit.formatted(" 두 번째 "))).isEqualTo(200);
		assertThat(patch(path, cookie, "{\"title\":\"이름\"}")).isEqualTo(200);
		assertThat(patch(path, cookie, edit.formatted("가".repeat(2001)))).isEqualTo(400);
		assertThat(jdbcTemplate.queryForObject("SELECT note FROM focus_sessions WHERE id=?", String.class,
				id.toString())).isEqualTo("두 번째");
		get(path, cookie(user()), 404);
		assertThat(get(path, cookie(member), 200).path("data").path("record").path("note").asString())
				.isEqualTo("두 번째");
		assertThat(patch(path, cookie, edit.formatted("　 \\n"))).isEqualTo(200);
		assertThat(jdbcTemplate.queryForObject("SELECT note FROM focus_sessions WHERE id=?", String.class,
				id.toString())).isNull();
		var row = get(path, cookie, 200).path("data").path("record");
		assertThat(row.path("focusSeconds").asInt()).isEqualTo(42);
		assertThat(row.path("reward").isNumber()).isFalse();
	}
}
