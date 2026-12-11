# SessionRewardTest.java

[SessionRewardTest.java](../../../backend/src/test/java/com/wuxiamate/growth/SessionRewardTest.java)

SessionRewardTest에서 입관 과목과 시험 서버 저장을 처리한다.

변경된 구현을 아래에 표시했다.

```java
	private UUID start(User user, SessionKind kind) {
		boolean seclusion = kind == SessionKind.SECLUSION;
		var request = new StartFocusSessionRequest(UUID.randomUUID(), UUID.randomUUID(), kind, "성장 검증",
				seclusion ? 3000 : null, seclusion ? SessionPlace.CAVE : SessionPlace.YARD,
				Instant.now().minusSeconds(90_000).atOffset(ZoneOffset.UTC), null, null, null, null, null);
		return focusSessionService.start(user.getId(), request).session().getId();
	}

	private void finish(UUID sessionId, int focus, int away, String endReason) {
```
