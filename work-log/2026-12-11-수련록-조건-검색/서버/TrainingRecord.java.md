# TrainingRecord.java

[TrainingRecord.java](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/TrainingRecord.java)

TrainingRecord에서 수련록 조건 검색을 처리한다.

변경된 구현을 아래에 표시했다.

```java

	public record Detail(TrainingRecord record, java.util.List<Segment> segments, java.util.List<Event> events) {
	}

	public record Dates(java.util.List<Day> days, long totalDays, int page, int size) {
	}

	public record Day(LocalDate date, int sessionCount, long focusSeconds) {
	}
}
```
