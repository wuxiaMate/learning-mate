# SessionEventApiTest.java

두 종료 사유, 재실행, 1시간 경계, 재개 경쟁과 수동 출관 경합을 실제 MySQL로 확인한다. [원본 파일](../../../backend/src/test/java/com/wuxiamate/focus/SessionEventApiTest.java)

```java
package com.wuxiamate.focus;
import static org.assertj.core.api.Assertions.assertThat;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import com.wuxiamate.focus.dao.SessionEventDao;
import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.focus.enums.EventReason;
import com.wuxiamate.focus.enums.EventSource;
import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.focus.service.SessionAutoEndJob;
import com.wuxiamate.focus.service.SessionEndService;
import com.wuxiamate.focus.service.SessionResultService;
class SessionEventApiTest {

// ... 기존 구현 생략

// 추가 또는 수정
	@Test
	void 자동_종료는_사유별_종료_시각을_쓰고_다시_실행해도_한_번만_정산한다() throws Exception {
		var paused = enter(3900);
		Instant pauseStarted = paused.startedAt().plusSeconds(180);
		assertThat(post(paused.path(), paused.cookie(),
				batch(paused.device(), event("PAUSE", "USER", null, pauseStarted))).statusCode()).isEqualTo(200);
		var disconnected = enter(3900);
		Instant lastSeen = disconnected.startedAt().plusSeconds(120);
		setLastSeen(disconnected, lastSeen);

		var lock = lockProvider.lock(new LockConfiguration(Instant.now(), "focus-session-auto-end",
				Duration.ofMinutes(1), Duration.ZERO)).orElseThrow();
		try {
			autoEndJob.run();
			assertThat(jdbc.queryForObject("SELECT status FROM focus_sessions WHERE id = ?", String.class,
					paused.id().toString())).isEqualTo("ACTIVE");
		} finally {
			lock.unlock();
		}
		autoEndJob.run();
		autoEndJob.run();

		assertAutoEnd(paused, pauseStarted, "PAUSE_TIMEOUT", 180);
		assertAutoEnd(disconnected, lastSeen, "CONNECTION_LOST", 120);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM shedlock WHERE name = 'focus-session-auto-end'",
				Integer.class)).isEqualTo(1);
	}

	@Test
	void 자동_종료는_한_시간_경계와_조회_후_재개된_세션을_다시_확인한다() throws Exception {
		var stillActive = enter(3930);
		Instant lastSeen = stillActive.startedAt().plusSeconds(300);
		setLastSeen(stillActive, lastSeen);
		UUID user = sessionOwner(stillActive);
		sessionEndService.endExpired(user, stillActive.id(), lastSeen);
		var snapshot = jdbc.queryForObject("SELECT status FROM focus_sessions WHERE id = ?", String.class,
				stillActive.id().toString());
		assertThat(snapshot).isEqualTo("ACTIVE");

		Instant staleCutoff = lastSeen.plusSeconds(1);
		assertThat(post(stillActive.path(), stillActive.cookie(),
				batch(stillActive.device(), event("FOCUS", "USER", null, Instant.now()))).statusCode()).isEqualTo(200);
		sessionEndService.endExpired(user, stillActive.id(), staleCutoff);
		assertThat(jdbc.queryForObject("SELECT status FROM focus_sessions WHERE id = ?", String.class,
				stillActive.id().toString())).isEqualTo("ACTIVE");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM session_rewards WHERE session_id = ?",
				Integer.class, stillActive.id().toString())).isZero();
	}

	@Test
	void 수동_출관과_자동_종료가_겹쳐도_END와_보상은_한_건이다() throws Exception {
		var admission = enter(3900);
		setLastSeen(admission, admission.startedAt().plusSeconds(180));
		UUID user = sessionOwner(admission);
		var startTogether = new CountDownLatch(1);
		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			var automatic = executor.submit(() -> {
				startTogether.await();
				sessionEndService.endExpired(user, admission.id(), Instant.now().minusSeconds(3600));
				return null;
			});
			var manual = executor.submit(() -> {
				startTogether.await();
				return post(endPath(admission), admission.cookie(),
						endBody(admission.device(), admission.startedAt().plusSeconds(240)));
			});
			startTogether.countDown();
			automatic.get(10, TimeUnit.SECONDS);
			var response = manual.get(10, TimeUnit.SECONDS);
			assertThat(response.statusCode()).isEqualTo(200);
			var data = json.readTree(response.body()).path("data");
			var reason = data.path("endReason").asString();
			assertThat(reason).isIn("USER", "CONNECTION_LOST");
			int minutes = "USER".equals(reason) ? 4 : 3;
			assertThat(data.at("/reward/amount").asInt()).isEqualTo(minutes);
			assertRewardStorage(admission.id(), minutes);
		}
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).extracting(SessionEvent::getType)
				.containsExactly(EventType.START, EventType.END);
	}

	private void setLastSeen(Admission admission, Instant lastSeenAt) {
		jdbc.update("UPDATE focus_sessions SET last_seen_at = TIMESTAMPADD(MICROSECOND, ?, started_at) WHERE id = ?",
				ChronoUnit.MICROS.between(admission.startedAt(), lastSeenAt), admission.id().toString());
	}

	private UUID sessionOwner(Admission admission) {
		return UUID.fromString(jdbc.queryForObject("SELECT user_id FROM focus_sessions WHERE id = ?",
				String.class, admission.id().toString()));
	}

	private void assertAutoEnd(Admission admission, Instant endedAt, String reason, int focusSeconds) throws Exception {
		String id = admission.id().toString();
		var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port
				+ "/api/sessions/" + id + "/recovery-result"))
				.header("Cookie", admission.cookie()).GET().build();
		var response = http.send(request, HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).isEqualTo(200);
		var result = json.readTree(response.body()).path("data");
		assertThat(result.path("endReason").asString()).isEqualTo(reason);
		assertThat(Instant.parse(result.path("endedAt").asString())).isEqualTo(endedAt);
		assertThat(result.path("focusSeconds").asInt()).isEqualTo(focusSeconds);
		var endEvents = eventDao.findAllBySessionIdOrderBySeqAsc(admission.id()).stream()
				.filter(event -> event.getType() == EventType.END).toList();
		assertThat(endEvents).singleElement().satisfies(event -> {
			assertThat(event.getOccurredAt()).isEqualTo(endedAt);
			assertThat(event.getSource()).isEqualTo(EventSource.SYSTEM);
		});
		assertThat(jdbc.queryForObject("SELECT version FROM focus_sessions WHERE id = ?", Integer.class, id)).isEqualTo(1);
		assertRewardStorage(admission.id(), focusSeconds / 60);
	}
```
