# TrainingRecordApiTest.java · FC-QT-100-004-복수-목표

[원본](../../../backend/src/test/java/com/wuxiamate/focus/TrainingRecordApiTest.java) · [작업 기록](../README.md)

수정 및 재조회 검증 절차를 표시한다. 한 회차로 순공 30분·90분 동시 달성과 개별 지급 검증에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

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

/** 회원별 종료 회차의 조회와 수정 권한 검증 */
class TrainingRecordApiTest extends FocusDataApiTestSupport {
// 수정 · 수정 및 재조회 검증 절차를 표시한다
	/** 1. 본인 회차의 이름 변경과 순공 불변 및 타인 요청 거부 확인 */
	@Test
	void editsOnlyOwnedRecordMetadataAndPreservesFocus() throws Exception {
		var member = user();
		var other = user();
		var start = Instant.parse("2026-12-01T00:00:00Z");
// … 기존 구현 생략
		assertThat(detail.path("title").asString()).isEqualTo("새 이름");
		assertThat(detail.path("focusSeconds").asInt()).isEqualTo(42);
	}

	/** 1. 로그인 쿠키와 수정 본문 전송 후 HTTP 상태 반환 */
	private int patch(String path, String cookie, String body) throws Exception {
		URI address = uri(path);
		var request = HttpRequest.newBuilder(address).header("Cookie", cookie)
				.header("Content-Type", "application/json")
				.method("PATCH", HttpRequest.BodyPublishers.ofString(body)).build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
	}

	/** 1. 조건에 맞는 날짜 목록과 선택한 날짜의 필터 적용 결과 비교 */
	@Test
	void searchesMatchingDatesBeforeFetchingOnlyTheirMatchingRows() throws Exception {
		var member = user();
		Instant first = Instant.parse("2026-12-01T00:00:00Z");
		for (int day = 0; day < 11; day++) {
// … 기존 구현 생략
		assertThat(rows.get(0).path("title").asString()).isEqualTo("Review");
		get("/api/records/search?date=2026-11-01&month=12&" + filters, cookie, 400);
	}

	/** 1. 한국 날짜 경계와 본인 종료 회차의 상세 조회 범위 검증 */
	@Test
	void calendarAndDetailUseKoreanDateAndOnlyReturnOwnedEndedRecords() throws Exception {
		var member = user();
		var other = user();
		var before = Instant.parse("2026-12-01T14:59:00Z");
```
