# TrainingRecord.java

[TrainingRecord.java](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/TrainingRecord.java)

TrainingRecord에서 수련록 서버 상세와 기록 보존을 처리한다.

변경된 구현을 아래에 표시했다.

```java
		String subjectName, UUID examId, String examName, Instant startedAt, Instant endedAt,
		Integer targetSeconds, int focusSeconds, Integer focusRate, int awaySeconds, int unknownSeconds,
		int pausedSeconds, String endReason) {

	public record Segment(String state, Instant startedAt, Instant endedAt, int seconds) {
	}

	public record Event(String type, String reason, Instant occurredAt) {
	}

	public record Detail(TrainingRecord record, java.util.List<Segment> segments, java.util.List<Event> events) {
	}

	public record Day(LocalDate date, int sessionCount, long focusSeconds) {
	}
}
```
