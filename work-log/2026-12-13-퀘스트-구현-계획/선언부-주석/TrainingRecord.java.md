# TrainingRecord.java · 선언부-주석

[원본](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/TrainingRecord.java) · [작업 기록](../README.md)

수련록에 표시할 종료 회차와 내공·메모 정보 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.focus.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// 수정 · 수련록에 표시할 종료 회차와 내공·메모 정보 역할을 선언에 명시했다
/** 수련록에 표시할 종료 회차와 내공·메모 정보 */
public record TrainingRecord(UUID id, int roundNo, String title, String kind, UUID subjectId,
		String subjectName, UUID examId, String examName, Instant startedAt, Instant endedAt,
		Integer targetSeconds, int focusSeconds, Integer focusRate, int awaySeconds, int unknownSeconds,
		int pausedSeconds, String endReason, Integer reward, Boolean penalized, String note) {

	/** 수련 상태별 시작·종료 시각과 경과 시간 */
	public record Segment(String state, Instant startedAt, Instant endedAt, int seconds) {
	}

	/** 회차의 상태 변경 사건과 발생 시각 */
	public record Event(String type, String reason, Instant occurredAt) {
	}

	/** 회차와 수련 구간 및 상태 변경 이력 */
	public record Detail(TrainingRecord record, List<Segment> segments, List<Event> events) {
	}

	/** 검색 결과의 날짜 목록과 페이지 정보 */
	public record Dates(List<Day> days, long totalDays, int page, int size) {
	}

	/** 날짜별 회차 수와 합산 순공 */
	public record Day(LocalDate date, int sessionCount, long focusSeconds) {
	}
}
```
