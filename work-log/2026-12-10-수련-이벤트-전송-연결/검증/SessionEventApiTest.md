# SessionEventApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/focus/SessionEventApiTest.java)

실제 HTTP와 MySQL로 중복·전체 롤백·권한·하트비트·연결 공백을 검증한다.

```java
// 추가
import static org.assertj.core.api.Assertions.assertThat;

// ... 기존 구현 생략

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"local", "test"})
class SessionEventApiTest {

// ... 기존 구현 생략

	@Test
	void 같은_이벤트는_한번만_저장하고_빈_묶음은_이벤트를_만들지_않는다() throws Exception {
		var admission = enter();
		var pause = event("PAUSE", "USER", null, admission.startedAt().plusSeconds(20));
		var focus = event("FOCUS", "USER", null, admission.startedAt().plusSeconds(30));
		var response = post(admission.path(), admission.cookie(), batch(admission.device(), pause, focus, pause));
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(json.readTree(response.body()).path("data").path("currentState").asString()).isEqualTo("FOCUS");
		assertThat(post(admission.path(), admission.cookie(), batch(admission.device(), pause, focus)).statusCode())
				.isEqualTo(200);

		jdbc.update("UPDATE focus_sessions SET last_seen_at = started_at WHERE id = ?", admission.id().toString());
		var heartbeat = post(admission.path(), admission.cookie(), batch(admission.device()));
		assertThat(heartbeat.statusCode()).isEqualTo(200);
		var seen = Instant.parse(json.readTree(heartbeat.body()).path("data").path("lastSeenAt").asString());
		assertThat(seen).isAfter(admission.startedAt());
		var stored = eventDao.findAllBySessionIdOrderBySeqAsc(admission.id());
		assertThat(stored).extracting(SessionEvent::getType)
				.containsExactly(EventType.START, EventType.PAUSE, EventType.FOCUS);
		assertThat(stored).extracting(SessionEvent::getSeq).containsExactly(1, 2, 3);
	}

	@Test
	void 시각이_역순이거나_미래면_묶음_전체를_거절한다() throws Exception {
		var admission = enter();
		var pause = event("PAUSE", "USER", null, admission.startedAt().plusSeconds(30));
		var earlier = event("FOCUS", "USER", null, admission.startedAt().plusSeconds(29));
		assertError(post(admission.path(), admission.cookie(), batch(admission.device(), pause, earlier)),
				400, "INVALID_EVENT_TIME");
		var future = event("PAUSE", "USER", null, Instant.now().plusSeconds(90));
		assertError(post(admission.path(), admission.cookie(), batch(admission.device(), future)),
				400, "INVALID_EVENT_TIME");
		var noReason = event("UNKNOWN", "AI", null, admission.startedAt().plusSeconds(10));
		assertError(post(admission.path(), admission.cookie(), batch(admission.device(), noReason)),
				400, "VALIDATION_FAILED");
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).hasSize(1);
	}

	@Test
	void 계정과_기기를_검사하고_종료된_세션에서는_신규_이벤트를_거절한다() throws Exception {
		var admission = enter();
		assertError(post(admission.path(), null, batch(admission.device())), 401, "UNAUTHENTICATED");
		assertError(post(admission.path(), createLogin(), batch(admission.device())), 404, "SESSION_NOT_FOUND");
		assertError(post(admission.path(), admission.cookie(), batch(UUID.randomUUID().toString())),
				409, "SESSION_ON_OTHER_DEVICE");
		var pause = event("PAUSE", "SYSTEM", "HIDDEN", admission.startedAt().plusSeconds(30));
		assertThat(post(admission.path(), admission.cookie(), batch(admission.device(), pause)).statusCode())
				.isEqualTo(200);
		jdbc.update("UPDATE focus_sessions SET status='ENDED', ended_at=state_changed_at, focus_seconds=0,"
				+ " end_reason='USER', calc_version=1 WHERE id=?", admission.id().toString());
		assertThat(post(admission.path(), admission.cookie(), batch(admission.device(), pause)).statusCode())
				.isEqualTo(200);
		assertError(post(admission.path(), admission.cookie(), batch(admission.device(),
				event("FOCUS", "USER", null, admission.startedAt().plusSeconds(50)))),
				409, "SESSION_ALREADY_ENDED");
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).hasSize(2);
	}

	@Test
	void 두_분을_초과한_연결_공백은_서버_일시정지를_남긴다() throws Exception {
		var admission = enter(180);
		jdbc.update("""
				UPDATE focus_sessions SET last_seen_at = TIMESTAMPADD(SECOND, 54, started_at)
				WHERE id = ?
				""", admission.id().toString());
		var heartbeat = post(admission.path(), admission.cookie(), batch(admission.device()));
		assertThat(heartbeat.statusCode()).isEqualTo(200);
		assertThat(json.readTree(heartbeat.body()).path("data").path("currentState").asString()).isEqualTo("PAUSED");
		assertThat(post(admission.path(), admission.cookie(), batch(admission.device())).statusCode()).isEqualTo(200);
		var stored = eventDao.findAllBySessionIdOrderBySeqAsc(admission.id());
		assertThat(stored).extracting(SessionEvent::getType).containsExactly(EventType.START, EventType.PAUSE);
		assertThat(stored.getLast().getReason()).isEqualTo(EventReason.CONNECTION_GAP);
		assertThat(stored.getLast().getOccurredAt()).isEqualTo(admission.startedAt().plusSeconds(54));
	}
```
