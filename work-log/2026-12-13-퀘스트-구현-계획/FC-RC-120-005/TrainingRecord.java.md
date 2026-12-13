# TrainingRecord.java · FC-RC-120-005

[원본](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/TrainingRecord.java) · [작업 기록](../README.md)

회차의 선택 메모를 전달한다. 수련록 메모 작성·변경·삭제 지원에 사용한다.

## 핵심 구현

```java
package com.wuxiamate.focus.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record TrainingRecord(UUID id, int roundNo, String title, String kind, UUID subjectId,
		String subjectName, UUID examId, String examName, Instant startedAt, Instant endedAt,
		Integer targetSeconds, int focusSeconds, Integer focusRate, int awaySeconds, int unknownSeconds,
// 수정 · 회차의 선택 메모를 전달한다
		int pausedSeconds, String endReason, Integer reward, Boolean penalized, String note) {

	public record Segment(String state, Instant startedAt, Instant endedAt, int seconds) {
	}

	public record Event(String type, String reason, Instant occurredAt) {
	}

	public record Detail(TrainingRecord record, List<Segment> segments, List<Event> events) {
	}

	public record Dates(List<Day> days, long totalDays, int page, int size) {
	}

	public record Day(LocalDate date, int sessionCount, long focusSeconds) {
	}
}
```
