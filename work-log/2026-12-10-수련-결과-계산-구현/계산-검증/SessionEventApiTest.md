# SessionEventApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/focus/SessionEventApiTest.java)

HTTP로 공백을 제외한 누적 순공을 확인하고, MySQL 구간 재생성·합계·계산 버전 저장을 검증한다.

```java
// 수정 또는 추가
import static org.assertj.core.api.Assertions.assertThat;

// ... 기존 구현 생략

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"local", "test"})
class SessionEventApiTest {

// ... 기존 구현 생략

	@Test
	void 진행_중_조회는_공백을_잘라_순공만_반환하고_결과를_저장하지_않는다() throws Exception {
		var admission = enter(240);
		jdbc.update("UPDATE focus_sessions SET last_seen_at = TIMESTAMPADD(SECOND, 75, started_at) WHERE id = ?",
				admission.id().toString());
		String path = "/api/sessions/active?clientDeviceId=" + admission.device();
		var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
				.header("Cookie", admission.cookie()).GET().build();
		var response = http.send(request, HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(json.readTree(response.body()).path("data").path("focusSecondsSoFar").asInt()).isEqualTo(75);
		assertThat(jdbc.queryForObject("SELECT focus_seconds FROM focus_sessions WHERE id = ?",
				Integer.class, admission.id().toString())).isNull();
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).hasSize(1);

		assertThat(post(admission.path(), admission.cookie(), batch(admission.device())).statusCode()).isEqualTo(200);
		var afterHeartbeat = http.send(request, HttpResponse.BodyHandlers.ofString());
		assertThat(json.readTree(afterHeartbeat.body()).path("data").path("focusSecondsSoFar").asInt()).isEqualTo(75);
	}

	@Test
	void 계산한_구간과_합계와_버전을_같은_트랜잭션에서_다시_만든다() throws Exception {
		var admission = enter();
		var start = admission.startedAt();
		var eventBatch = batch(admission.device(),
				event("AWAY", "AI", null, start.plusSeconds(10)),
				event("FOCUS", "AI", null, start.plusSeconds(20)),
				event("UNKNOWN", "AI", "OCCLUDED", start.plusSeconds(30)),
				event("PAUSE", "USER", null, start.plusSeconds(35)),
				event("FOCUS", "USER", null, start.plusSeconds(40)));
		assertThat(post(admission.path(), admission.cookie(), eventBatch).statusCode()).isEqualTo(200);

		String id = admission.id().toString();
		for (int attempt = 0; attempt < 2; attempt++) {
			new TransactionTemplate(transactions).executeWithoutResult(status -> {
				jdbc.queryForObject("SELECT id FROM focus_sessions WHERE id = ? FOR UPDATE", String.class, id);
				resultService.saveResult(admission.id(), start.plusSeconds(60));
			});
		}

		var row = jdbc.queryForMap("""
				SELECT focus_seconds, away_seconds, unknown_seconds, paused_seconds,
					away_count, calc_version, focus_rate, calculated_at
				FROM focus_sessions WHERE id = ?
				""", id);
		assertThat(((Number) row.get("focus_seconds")).intValue()).isEqualTo(40);
		assertThat(((Number) row.get("away_seconds")).intValue()).isEqualTo(10);
		assertThat(((Number) row.get("unknown_seconds")).intValue()).isEqualTo(5);
		assertThat(((Number) row.get("paused_seconds")).intValue()).isEqualTo(5);
		assertThat(((Number) row.get("away_count")).intValue()).isEqualTo(1);
		assertThat(((Number) row.get("calc_version")).intValue()).isEqualTo(1);
		assertThat(((Number) row.get("focus_rate")).intValue()).isEqualTo(72);
		assertThat(row.get("calculated_at")).isNotNull();
		assertThat(jdbc.queryForList("SELECT seconds FROM focus_segments WHERE session_id = ? ORDER BY seq",
				Integer.class, id)).containsExactly(10, 10, 10, 5, 5, 20);
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).hasSize(6);
	}
```
