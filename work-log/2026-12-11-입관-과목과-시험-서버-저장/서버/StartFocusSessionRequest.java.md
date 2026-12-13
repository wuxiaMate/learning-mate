# StartFocusSessionRequest.java

[StartFocusSessionRequest.java](../../../backend/src/main/java/com/wuxiamate/focus/dto/request/StartFocusSessionRequest.java)

StartFocusSessionRequest에서 입관 과목과 시험 서버 저장을 처리한다.

변경된 구현을 아래에 표시했다.

```java
		@NotNull SessionPlace placeCode,
		@NotNull OffsetDateTime startedAt,
		@Pattern(regexp = "PC_WEB|MOBILE_WEB") String clientPlatform,
		@Size(max = 40) String clientAppVersion,
		UUID planId,
		UUID subjectId,
		UUID examId) {
}
```
