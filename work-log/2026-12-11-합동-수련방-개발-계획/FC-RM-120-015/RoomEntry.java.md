# RoomEntry.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomEntry.java)

방 준비에 필요한 입장 방식과 내 멤버 정보를 정의하고 성공 시 입장 ID와 자리 모드를 제공한다.

```java
import java.util.UUID;

public record RoomEntry(RoomSummary room, String nicknameRule, boolean owned, boolean passwordRequired,
		Member member) {
	// ... 멤버 선언 생략
	public record Participation(UUID participationId, RoomEntry entry, RoomSeatChoice.Mode displayMode) {
	} // 추가
}
```
