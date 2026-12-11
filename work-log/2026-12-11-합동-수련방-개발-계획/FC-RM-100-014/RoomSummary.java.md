# RoomSummary.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSummary.java)

공개 목록 응답을 정의한다. 비밀번호 잠금 여부를 반환한다.

```java
public record RoomSummary(UUID id, String name, RoomCategory category, int goalMinutes, int capacity,
		String description, boolean passwordProtected, int memberCount, int studyingCount, boolean member) {
} // 추가
```
