# RoomSeatUpdateRequest.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSeatUpdateRequest.java)

현재 입장 ID, 자리 버전, 닉네임·상태·자리 모드를 검증한다.

```java
public record RoomSeatUpdateRequest(/* ... 입력 항목 생략 */) {
  RoomSeatChoice seatChoice() {
    return new RoomSeatChoice(displayMode, petLook, Boolean.TRUE.equals(videoAgreed));
  }
}
```
