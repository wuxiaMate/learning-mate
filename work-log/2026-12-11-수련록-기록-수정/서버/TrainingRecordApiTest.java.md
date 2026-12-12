# TrainingRecordApiTest.java

[TrainingRecordApiTest.java](../../../backend/src/test/java/com/wuxiamate/focus/TrainingRecordApiTest.java)

TrainingRecordApiTest에서 수련록 기록 수정을 처리한다.

변경된 구현을 아래에 표시했다.

```java
package com.wuxiamate.focus;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.wuxiamate.support.FocusDataApiTestSupport;

class TrainingRecordApiTest extends FocusDataApiTestSupport {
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

	private int patch(String path, String cookie, String body) throws Exception {
		URI address = uri(path);
		var request = HttpRequest.newBuilder(address).header("Cookie", cookie)
				.header("Content-Type", "application/json")
				.method("PATCH", HttpRequest.BodyPublishers.ofString(body)).build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
	}

	@Test
	void searchesMatchingDatesBeforeFetchingOnlyTheirMatchingRows() throws Exception {
		var member = user();
		Instant first = Instant.parse("2026-12-01T00:00:00Z");
```
