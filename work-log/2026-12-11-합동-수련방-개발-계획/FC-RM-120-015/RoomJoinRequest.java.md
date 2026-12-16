# RoomJoinRequest.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomJoinRequest.java)

입장 입력을 검증하고 현재 입장에서 명시적으로 동의한 값만 자리 선택에 전달한다.

```java
public record RoomJoinRequest(
		// ... 입력 필드 선언 생략
		Boolean videoAgreed) {
	RoomSeatChoice seatChoice() { // 추가
		return new RoomSeatChoice(displayMode, petLook, Boolean.TRUE.equals(videoAgreed));
	}
	// ... 기존 구현 생략
}
```
