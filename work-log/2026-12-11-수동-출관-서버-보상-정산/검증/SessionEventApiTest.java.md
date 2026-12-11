# SessionEventApiTest.java

동시·순차 재시도의 응답 일치, DB 보상 및 원장 단일 반영, 폐관 목표 보너스, 폐기 미지급을 검증한다. [원본 파일](../../../backend/src/test/java/com/wuxiamate/focus/SessionEventApiTest.java)

```java
package com.wuxiamate.focus;
import static org.assertj.core.api.Assertions.assertThat;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
class SessionEventApiTest {

// ... 기존 구현 생략
// 수정
	@Test
	void 출관을_동시에_재시도해도_END와_결과_저장은_한번이고_다시_입관할_수_있다() throws Exception {
		var admission = enter(180);
		var start = admission.startedAt();
		assertThat(post(admission.path(), admission.cookie(), batch(admission.device(),
				event("PAUSE", "USER", null, start.plusSeconds(30)),
				event("FOCUS", "USER", null, start.plusSeconds(50)))).statusCode()).isEqualTo(200);
		String path = endPath(admission);
		var body = endBody(admission.device(), start.plusSeconds(150));
		HttpResponse<String> closed;
		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			var startTogether = new CountDownLatch(1);
			Callable<HttpResponse<String>> endRequest = () -> {
				startTogether.await();
				return post(path, admission.cookie(), body);
			};
			var first = executor.submit(endRequest);
			var second = executor.submit(endRequest);
			startTogether.countDown();
			closed = first.get(10, TimeUnit.SECONDS);
			var retried = second.get(10, TimeUnit.SECONDS);
			assertThat(retried.body()).isEqualTo(closed.body());
			assertThat(retried.statusCode()).isEqualTo(200);
		}
		assertThat(closed.statusCode()).isEqualTo(200);
		var data = json.readTree(closed.body()).path("data");
		assertThat(data.path("focusSeconds").asInt()).isEqualTo(130);
		assertThat(data.path("pausedSeconds").asInt()).isEqualTo(20);
		assertThat(data.path("status").asString()).isEqualTo("ENDED");
		assertThat(data.path("endReason").asString()).isEqualTo("USER");
		var reward = data.path("reward");
		assertThat(reward.path("status").asString()).isEqualTo("GRANTED");
		assertThat(reward.path("amount").asInt()).isEqualTo(2);
		assertThat(post(path, admission.cookie(), body).body()).isEqualTo(closed.body());
		var savedRewardRequest = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port
				+ "/api/sessions/" + admission.id() + "/reward"))
				.header("Cookie", admission.cookie()).GET().build();
		var savedReward = http.send(savedRewardRequest, HttpResponse.BodyHandlers.ofString());
		assertThat(savedReward.statusCode()).isEqualTo(200);
		assertThat(json.readTree(savedReward.body()).path("data")).isEqualTo(reward);
		assertRewardStorage(admission.id(), 2);
		assertThat(post(path, admission.cookie(), endBody(admission.device(), start.plusSeconds(151))).body())
				.isEqualTo(closed.body());
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).extracting(SessionEvent::getType)
				.containsExactly(EventType.START, EventType.PAUSE, EventType.FOCUS, EventType.END);
		assertThat(jdbc.queryForList("SELECT seconds FROM focus_segments WHERE session_id = ? ORDER BY seq",
				Integer.class, admission.id().toString())).containsExactly(30, 20, 100);
		assertThat(jdbc.queryForObject("SELECT version FROM focus_sessions WHERE id = ?", Integer.class,
				admission.id().toString())).isEqualTo(1);
		var next = startSession(admission.cookie(), admission.device(), Instant.now());
		assertThat(next.statusCode()).isEqualTo(201);
		assertThat(json.readTree(next.body()).path("data").path("roundNo").asInt()).isEqualTo(2);
	}


	@Test
	void 폐관_목표를_달성하면_확정된_집중률로_보너스를_정산한다() throws Exception {
		String cookie = createLogin();
		String device = UUID.randomUUID().toString();
		Instant start = Instant.now().minusSeconds(330).truncatedTo(ChronoUnit.SECONDS);
		var created = post("/api/sessions", cookie, Map.of("clientKey", UUID.randomUUID().toString(),
				"clientDeviceId", device, "kind", "SECLUSION", "title", "폐관 보상 검증",
				"placeCode", "CAVE", "targetSeconds", 300, "startedAt", start.toString()));
		assertThat(created.statusCode()).isEqualTo(201);
		var id = UUID.fromString(json.readTree(created.body()).at("/data/id").asString());
		var ended = post("/api/sessions/" + id + "/end", cookie, endBody(device, start.plusSeconds(300)));
		assertThat(ended.statusCode()).isEqualTo(200);
		var reward = json.readTree(ended.body()).at("/data/reward");
		assertThat(reward.path("amount").asInt()).isEqualTo(6);
		assertThat(reward.path("goalReached").asBoolean()).isTrue();
		assertRewardStorage(id, 6);
	}

	private void assertRewardStorage(UUID id, long amount) {
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM session_rewards WHERE session_id = ?",
				Integer.class, id.toString())).isEqualTo(1);
		assertThat(jdbc.queryForObject("""
				SELECT COUNT(*) FROM inner_power_ledger l JOIN session_rewards r ON l.session_reward_id = r.id
				WHERE r.session_id = ?
				""", Integer.class, id.toString())).isEqualTo(amount > 0 ? 1 : 0);
		assertThat(jdbc.queryForObject("""
				SELECT COALESCE(g.inner_power, 0) FROM focus_sessions f
				LEFT JOIN user_growth g ON g.user_id = f.user_id WHERE f.id = ?
				""", Long.class, id.toString())).isEqualTo(amount);
	}

	@Test
	void 한_초_미만은_구간_경계를_넘어도_폐기하고_같은_결과를_반환한다() throws Exception {
		String cookie = createLogin();
		String device = UUID.randomUUID().toString();
		Instant start = Instant.now().minusSeconds(3).truncatedTo(ChronoUnit.SECONDS).plusMillis(900);
		var created = startSession(cookie, device, start);
		assertThat(created.statusCode()).isEqualTo(201);
		String id = json.readTree(created.body()).path("data").path("id").asString();
		String path = "/api/sessions/" + id + "/end";
		var response = post(path, cookie, endBody(device, start.plusMillis(200)));
		assertThat(response.statusCode()).isEqualTo(200);
		var data = json.readTree(response.body()).path("data");
		assertThat(data.path("status").asString()).isEqualTo("DISCARDED");
		assertThat(data.at("/reward/status").asString()).isEqualTo("NOT_ELIGIBLE");
		assertThat(data.at("/reward/reasonCode").asString()).isEqualTo("SESSION_DISCARDED");
		assertRewardStorage(UUID.fromString(id), 0);
		assertThat(data.path("focusSeconds").asInt()).isZero();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM focus_segments WHERE session_id = ?", Integer.class, id))
				.isZero();
		assertThat(post(path, cookie, endBody(device, start.plusSeconds(1))).body())
				.isEqualTo(response.body());
	}
// ... 기존 구현 생략
```
