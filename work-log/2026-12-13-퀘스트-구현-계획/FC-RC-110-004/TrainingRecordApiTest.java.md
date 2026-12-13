# TrainingRecordApiTest.java · FC-RC-110-004

[원본](../../../backend/src/test/java/com/wuxiamate/focus/TrainingRecordApiTest.java) · [작업 기록](../README.md)

다른 세션의 소유권을 확인한다. 본인 수련 상세에서 저장 메모 다시 표시에 사용한다.

## 핵심 구현

```java
package com.wuxiamate.focus;
// … 기존 구현 생략
import static org.assertj.core.api.Assertions.assertThat;
// … 기존 구현 생략
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
// … 기존 구현 생략
import org.junit.jupiter.api.Test;
// … 기존 구현 생략
import com.wuxiamate.support.FocusDataApiTestSupport;
// … 기존 구현 생략
class TrainingRecordApiTest extends FocusDataApiTestSupport {
// … 기존 구현 생략
	void editsAndClearsOneNoteWithoutChangingFocusOrReward() throws Exception {
		var member = user();
		var start = Instant.parse("2026-12-01T00:00:00Z");
// … 기존 구현 생략
		assertThat(patch(path, cookie, "{\"title\":\"이름\"}")).isEqualTo(200);
		assertThat(patch(path, cookie, edit.formatted("가".repeat(2001)))).isEqualTo(400);
		assertThat(jdbcTemplate.queryForObject("SELECT note FROM focus_sessions WHERE id=?", String.class,
				id.toString())).isEqualTo("두 번째");
// 수정 · 다른 세션의 소유권을 확인한다
		get(path, cookie(user()), 404);
		assertThat(get(path, cookie(member), 200).path("data").path("record").path("note").asString())
				.isEqualTo("두 번째");
		assertThat(patch(path, cookie, edit.formatted("　 \\n"))).isEqualTo(200);
		assertThat(jdbcTemplate.queryForObject("SELECT note FROM focus_sessions WHERE id=?", String.class,
				id.toString())).isNull();
		var row = get(path, cookie, 200).path("data").path("record");
		assertThat(row.path("focusSeconds").asInt()).isEqualTo(42);
```
