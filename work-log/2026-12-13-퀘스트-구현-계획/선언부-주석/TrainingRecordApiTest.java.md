# TrainingRecordApiTest.java · 선언부-주석

[원본](../../../backend/src/test/java/com/wuxiamate/focus/TrainingRecordApiTest.java) · [작업 기록](../README.md)

TrainingRecordApiTest.java의 검증 또는 표시 흐름을 선언부에서 설명한다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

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

import com.wuxiamate.support.FocusDataApiTestSupport;

// 수정 · TrainingRecordApiTest.java의 검증 또는 표시 흐름을 선언부에서 설명한다
/** 회원별 종료 회차의 조회와 수정 권한 검증 */
class TrainingRecordApiTest extends FocusDataApiTestSupport {
	@Test
	void editsOnlyOwnedRecordMetadataAndPreservesFocus() throws Exception {
		var member = user();
		var other = user();
// … 기존 구현 생략
	void calendarAndDetailUseKoreanDateAndOnlyReturnOwnedEndedRecords() throws Exception {
		var member = user();
		var other = user();
// … 기존 구현 생략
		get("/api/records/" + id, cookie(other), 404);
		get("/api/records/calendar?month=2026-12", null, 401);
	}

	/**
	 * 1. 짧은 회차의 메모 작성·수정 및 미전송 시 원본 보존 확인
	 * 2. 타인·진행 중 회차의 404와 길이 초과 요청의 400 검증
	 * 3. 새 로그인 세션에서 재조회 후 공백 삭제와 순공·내공 불변 확인
	 */
	@Test
	void editsAndClearsOneNoteWithoutChangingFocusOrReward() throws Exception {
		var member = user();
		var start = Instant.parse("2026-12-01T00:00:00Z");
		var id = session(member, 1, "ENDED", start, start.plusSeconds(42));
```
