# SessionEventApiTest.java

계획의 자정 넘김과 재시도, 서버 수련 환경 버전, 탈퇴 시 수련 종료를 실제 DB로 검증한다. [원본 파일](../../../backend/src/test/java/com/wuxiamate/focus/SessionEventApiTest.java)

```java
package com.wuxiamate.focus;
class SessionEventApiTest {

// ... 기존 구현 생략

// 추가 또는 수정
		assertThat(jdbc.queryForObject("SELECT version FROM focus_sessions WHERE id = ?", Integer.class, id)).isEqualTo(1);
		assertRewardStorage(admission.id(), focusSeconds / 60);
	}

	@Test
	void 출관이_자정을_넘겨_계획을_밀고_재시도에도_같은_이동_건수를_돌려준다() throws Exception {
		String cookie = createLogin();
		String device = UUID.randomUUID().toString();
		Instant start = Instant.parse("2026-12-10T14:56:00Z");
		var created = startSession(cookie, device, start);
		assertThat(created.statusCode()).isEqualTo(201);
		UUID id = UUID.fromString(json.readTree(created.body()).at("/data/id").asString());
		var admission = new Admission(cookie, device, id, start);
		UUID linked = insertPlan(admission, 0, 60);
		UUID overlapping = insertPlan(admission, 60, 180);
		UUID chained = insertPlan(admission, 300, 420);
		jdbc.update("UPDATE focus_sessions SET plan_id = ? WHERE id = ?", linked.toString(), id.toString());

		var body = endBody(device, start.plusSeconds(240));
		var response = post(endPath(admission), cookie, body);
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(json.readTree(response.body()).at("/data/pushedPlanCount").asInt()).isEqualTo(2);
		assertThat(post(endPath(admission), cookie, body).body()).isEqualTo(response.body());
		assertThat(jdbc.queryForObject("SELECT pushed_by_session_id FROM plans WHERE id = ?", String.class,
				linked.toString())).isNull();
		assertThat(jdbc.queryForObject("""
				SELECT TIMESTAMPDIFF(SECOND, f.started_at, p.starts_at)
				FROM plans p JOIN focus_sessions f ON f.id = p.pushed_by_session_id WHERE p.id = ?
				""", Integer.class, overlapping.toString())).isEqualTo(240);
		assertThat(jdbc.queryForObject("""
				SELECT TIMESTAMPDIFF(SECOND, f.started_at, p.starts_at)
				FROM plans p JOIN focus_sessions f ON f.id = p.pushed_by_session_id WHERE p.id = ?
				""", Integer.class, chained.toString())).isEqualTo(360);
		var next = send("GET", "/api/plans/next?after=" + start.plusSeconds(240), cookie, null);
		assertThat(next.statusCode()).isEqualTo(200);
		assertThat(json.readTree(next.body()).at("/data/id").asString()).isEqualTo(overlapping.toString());
	}

	@Test
	void 수련_환경을_종류별로_저장하고_오래된_버전으로는_덮어쓸_수_없다() throws Exception {
		String cookie = createLogin();
		String url = "/api/users/me/training-setup/";
		var seclusion = Map.of("minutes", 40, "place", "CAVE", "track", "WIND", "volume", 25,
				"skyTime", "TARGET", "incense", true, "version", 0);
		assertThat(send("PUT", url + "SECLUSION", cookie, seclusion).statusCode()).isEqualTo(200);
		var breathing = Map.of("place", "PLUM", "track", "RAIN", "volume", 35,
				"skyTime", "CLOCK", "incense", false, "version", 1);
		assertThat(send("PUT", url + "BREATHING", cookie, breathing).statusCode()).isEqualTo(200);
		assertError(send("PUT", url + "SECLUSION", cookie, seclusion), 409, "CONCURRENT_MODIFICATION");
		var result = json.readTree(send("GET", url + "SECLUSION", cookie, null).body());
		assertThat(result.at("/data/setup/minutes").asInt()).isEqualTo(40);
		assertThat(result.at("/data/setup/track").asString()).isEqualTo("WIND");
		assertThat(json.readTree(send("GET", url + "BREATHING", cookie, null).body())
				.at("/data/setup/place").asString()).isEqualTo("PLUM");
	}

	@Test
	void 탈퇴_요청은_진행_중_수련을_정산한_뒤_로그인_세션을_종료한다() throws Exception {
		var admission = enter(130);
		String url = "/api/users/me";
		var response = send("DELETE", url, admission.cookie(), null);
		assertThat(response.statusCode()).isEqualTo(204);
		assertThat(jdbc.queryForObject("SELECT status FROM focus_sessions WHERE id = ?", String.class,
				admission.id().toString())).isEqualTo("ENDED");
		assertRewardStorage(admission.id(), 2);
		assertThat(send("GET", "/api/sessions/active?clientDeviceId=" + admission.device(),
				admission.cookie(), null).statusCode()).isEqualTo(401);
	}

	private UUID insertPlan(Admission admission, int startsAt, int endsAt) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				INSERT INTO plans (id, user_id, title, color_key, starts_at, ends_at, target_minutes)
				SELECT ?, user_id, '계획 검증', 'BLUE', TIMESTAMPADD(SECOND, ?, started_at),
				TIMESTAMPADD(SECOND, ?, started_at), 1 FROM focus_sessions WHERE id = ?
				""", id.toString(), startsAt, endsAt, admission.id().toString());
		return id;
	}

	private HttpResponse<String> send(String method, String path, String cookie, Object body) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
				.header("Content-Type", "application/json")
				.header("Cookie", cookie)
				.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
						: HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
		return http.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private Map<String, String> endBody(String device, Instant endedAt) {
		return Map.of("clientDeviceId", device, "endedAt", endedAt.toString());
	}
```
