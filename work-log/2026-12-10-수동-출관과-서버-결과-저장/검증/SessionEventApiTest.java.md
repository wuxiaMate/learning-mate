# SessionEventApiTest.java

동시 출관, 재시도, 1초 경계, 타 계정 거부, 공백 제외, 재입관을 확인해요. [원본 파일](../../../backend/src/test/java/com/wuxiamate/focus/SessionEventApiTest.java)

```java
// 추가 또는 수정
package com.wuxiamate.focus;
// … 기존 구현 생략

// 추가 또는 수정
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"local", "test"})
class SessionEventApiTest {
	private final HttpClient http = HttpClient.newHttpClient();
	private final JsonMapper json = JsonMapper.builder().build();
	private final List<User> users = new ArrayList<>();

// … 기존 구현 생략

// 추가 또는 수정
	void 출관을_동시에_재시도해도_END와_결과_저장은_한번이고_다시_입관할_수_있다() throws Exception {
		var admission = enter();
		var start = admission.startedAt();
		assertThat(post(admission.path(), admission.cookie(), batch(admission.device(),
				event("PAUSE", "USER", null, start.plusSeconds(30)),
				event("FOCUS", "USER", null, start.plusSeconds(50)))).statusCode()).isEqualTo(200);
		String path = endPath(admission);
		var body = Map.of("endedAt", start.plusSeconds(70).toString());
		HttpResponse<String> closed;
		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			var first = executor.submit(() -> post(path, admission.cookie(), body));
			var second = executor.submit(() -> post(path, admission.cookie(), body));
			closed = first.get();
			assertThat(second.get().body()).isEqualTo(closed.body());
			assertThat(second.get().statusCode()).isEqualTo(200);
		}
		assertThat(closed.statusCode()).isEqualTo(200);
		var data = json.readTree(closed.body()).path("data");
		assertThat(data.path("focusSeconds").asInt()).isEqualTo(50);
		assertThat(data.path("pausedSeconds").asInt()).isEqualTo(20);
		assertThat(data.path("status").asString()).isEqualTo("ENDED");
		assertThat(data.path("endReason").asString()).isEqualTo("USER");
		assertThat(post(path, admission.cookie(), Map.of("endedAt", start.plusSeconds(71).toString())).body())
				.isEqualTo(closed.body());
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).extracting(SessionEvent::getType)
				.containsExactly(EventType.START, EventType.PAUSE, EventType.FOCUS, EventType.END);
		assertThat(jdbc.queryForList("SELECT seconds FROM focus_segments WHERE session_id = ? ORDER BY seq",
				Integer.class, admission.id().toString())).containsExactly(30, 20, 20);
		assertThat(jdbc.queryForObject("SELECT version FROM focus_sessions WHERE id = ?", Integer.class,
				admission.id().toString())).isEqualTo(1);
		var next = startSession(admission.cookie(), admission.device(), Instant.now());
		assertThat(next.statusCode()).isEqualTo(201);
		assertThat(json.readTree(next.body()).path("data").path("roundNo").asInt()).isEqualTo(2);
// … 기존 구현 생략

// 추가 또는 수정
	void 한_초_미만은_구간_경계를_넘어도_폐기하고_같은_결과를_반환한다() throws Exception {
		String cookie = createLogin();
		String device = UUID.randomUUID().toString();
		Instant start = Instant.now().minusSeconds(3).truncatedTo(ChronoUnit.SECONDS).plusMillis(900);
		var created = startSession(cookie, device, start);
		assertThat(created.statusCode()).isEqualTo(201);
		String id = json.readTree(created.body()).path("data").path("id").asString();
		String path = "/api/sessions/" + id + "/end";
		var response = post(path, cookie, Map.of("endedAt", start.plusMillis(200).toString()));
		assertThat(response.statusCode()).isEqualTo(200);
		var data = json.readTree(response.body()).path("data");
		assertThat(data.path("status").asString()).isEqualTo("DISCARDED");
		assertThat(data.path("focusSeconds").asInt()).isZero();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM focus_segments WHERE session_id = ?", Integer.class, id))
				.isZero();
		assertThat(post(path, cookie, Map.of("endedAt", start.plusSeconds(1).toString())).body())
				.isEqualTo(response.body());
	}
// … 기존 구현 생략
```
