# RoomSnapshot.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSnapshot.java)

좌석의 끊김 표시를 수련 상태와 구분한다.

```java
public record RoomSnapshot(/* ... 방과 자리 정보 생략 */) {
  public enum State {
    STUDYING, AWAY, IDLE, DISCONNECTING, OFFLINE // 수정
  }
}
```
