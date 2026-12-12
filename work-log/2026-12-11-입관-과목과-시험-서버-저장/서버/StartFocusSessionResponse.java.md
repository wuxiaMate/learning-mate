# StartFocusSessionResponse.java

[StartFocusSessionResponse.java](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/StartFocusSessionResponse.java)

StartFocusSessionResponse에서 입관 과목과 시험 서버 저장을 처리한다.

변경된 구현을 아래에 표시했다.

```java
		Integer targetSeconds,
		SessionPlace placeCode,
		Instant startedAt,
		UUID planId,
		UUID subjectId,
		UUID examId,
		Instant lastSeenAt,
		@JsonInclude(JsonInclude.Include.NON_NULL) Integer focusSecondsSoFar) {

	public static StartFocusSessionResponse from(FocusSession session) {
```

```java
	private static StartFocusSessionResponse from(FocusSession session, Integer focusSecondsSoFar) {
		return new StartFocusSessionResponse(
				session.getId(), session.getRoundNo(), session.getKind(), session.getStatus(),
				session.getCurrentState(), session.getTitle(), session.getTargetSeconds(),
				session.getPlaceCode(), session.getStartedAt(), session.getPlanId(), session.getSubjectId(), session.getExamId(),
				session.getLastSeenAt(), focusSecondsSoFar);
	}
}
```
