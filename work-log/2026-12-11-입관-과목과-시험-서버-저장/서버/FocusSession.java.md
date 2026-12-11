# FocusSession.java

[FocusSession.java](../../../backend/src/main/java/com/wuxiamate/focus/dto/FocusSession.java)

FocusSession에서 입관 과목과 시험 서버 저장을 처리한다.

변경된 구현을 아래에 표시했다.

```java

	private String title;

	private UUID planId;
	private UUID subjectId;
	private UUID examId;

	private Integer targetSeconds;

	private SessionPlace placeCode;
```

```java
	}

	public static FocusSession start(User user, int roundNo, UUID clientKey, SessionKind kind, String title,
			Integer targetSeconds, SessionPlace placeCode, UUID clientDeviceId, String clientPlatform,
			String clientAppVersion, Instant startedAt, Instant receivedAt, UUID planId, UUID subjectId, UUID examId) {
		FocusSession session = new FocusSession(receivedAt);
		session.userId = user.getId();
		session.roundNo = roundNo;
		session.clientKey = clientKey;
		session.kind = kind;
		session.title = title;
		session.planId = planId;
		session.subjectId = subjectId;
		session.examId = examId;
		session.targetSeconds = targetSeconds;
		session.placeCode = placeCode;
		session.clientDeviceId = clientDeviceId.toString();
		session.clientPlatform = clientPlatform;
```
