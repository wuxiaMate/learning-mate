# SessionEventApiTest.java

필수 UUID 누락, 기기 및 소유권 차단, 명시적 다른 기기 출관과 재시도가 새 수련에 영향을 주지 않는지 확인한다. [원본 파일](../../../backend/src/test/java/com/wuxiamate/focus/SessionEventApiTest.java)

```java
package com.wuxiamate.focus;
import static org.assertj.core.api.Assertions.assertThat;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import com.wuxiamate.focus.service.SessionResultService;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;
import com.wuxiamate.user.service.AccountPurgeService;
import tools.jackson.databind.json.JsonMapper;
class SessionEventApiTest {

// ... 기존 구현 생략
// 수정
	@Test
	void 일반_출관은_시작_기기에서만_되고_다른_기기_출관은_지정된_수련만_종료한다() throws Exception {
		var admission = enter();
		String device = UUID.randomUUID().toString();
		String path = endPath(admission);
		String remotePath = path + "-from-other-device";
		var remoteBody = Map.of("clientDeviceId", device);

		assertError(post(path, admission.cookie(), Map.of("endedAt", admission.startedAt().toString())),
				400, "VALIDATION_FAILED");
		assertError(post(path, admission.cookie(), endBody(device, admission.startedAt().plusSeconds(5))),
				409, "SESSION_ON_OTHER_DEVICE");
		assertError(post(remotePath, createLogin(), remoteBody), 404, "SESSION_NOT_FOUND");
		assertError(post(remotePath, admission.cookie(), Map.of("clientDeviceId", admission.device())),
				400, "VALIDATION_FAILED");
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id()))
				.extracting(SessionEvent::getType).containsExactly(EventType.START);

		var activeRequest = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port
				+ "/api/sessions/active?clientDeviceId=" + device))
				.header("Cookie", admission.cookie()).GET().build();
		var conflict = http.send(activeRequest, HttpResponse.BodyHandlers.ofString());
		assertError(conflict, 409, "SESSION_ON_OTHER_DEVICE");
		assertThat(json.readTree(conflict.body()).at("/error/details/sessionId").asString())
				.isEqualTo(admission.id().toString());

		var ended = post(remotePath, admission.cookie(), remoteBody);
		assertThat(ended.statusCode()).isEqualTo(200);
		assertThat(json.readTree(ended.body()).at("/data/status").asString()).isEqualTo("ENDED");
		assertThat(startSession(admission.cookie(), device, Instant.now()).statusCode()).isEqualTo(201);
		var replay = post(remotePath, admission.cookie(), remoteBody);
		assertThat(replay.statusCode()).isEqualTo(200);
		assertThat(replay.body()).isEqualTo(ended.body());
		assertThat(post(path, admission.cookie(), endBody(admission.device(), Instant.now())).body())
				.isEqualTo(ended.body());
		assertError(post(path, admission.cookie(), endBody(device, Instant.now())), 409, "SESSION_ON_OTHER_DEVICE");
		assertThat(http.send(activeRequest, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(200);
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id()))
				.extracting(SessionEvent::getType).containsExactly(EventType.START, EventType.END);
	}
// ... 기존 구현 생략
```
