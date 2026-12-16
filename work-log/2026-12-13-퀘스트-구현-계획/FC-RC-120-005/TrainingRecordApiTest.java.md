# TrainingRecordApiTest.java · FC-RC-120-005

[원본](../../../backend/src/test/java/com/wuxiamate/focus/TrainingRecordApiTest.java) · [작업 기록](../README.md)

실제 DB로 메모 접근 권한과 변경 규칙을 검증한다. 수련록 메모 작성·변경·삭제 지원에 사용한다.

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
	void calendarAndDetailUseKoreanDateAndOnlyReturnOwnedEndedRecords() throws Exception {
		var member = user();
		var other = user();
// … 기존 구현 생략
		assertThat(detail.at("/segments/0/seconds").asInt()).isEqualTo(42);
		get("/api/records/" + id, cookie(other), 404);
		get("/api/records/calendar?month=2026-12", null, 401);
	}
// 수정 · 실제 DB로 메모 접근 권한과 변경 규칙을 검증한다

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
		assertThat(patch(path, cookie, edit.formatted("　 \\n"))).isEqualTo(200);
		assertThat(jdbcTemplate.queryForObject("SELECT note FROM focus_sessions WHERE id=?", String.class,
				id.toString())).isNull();
		var row = get(path, cookie, 200).path("data").path("record");
		assertThat(row.path("focusSeconds").asInt()).isEqualTo(42);
		assertThat(row.path("reward").isNumber()).isFalse();
	}
}
```
