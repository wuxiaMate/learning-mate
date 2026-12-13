# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

소켓의 방·사용자·활성 입장을 함께 확인한다.

```java
public interface RoomDao {
    // ... 기존 메서드 생략
    Optional<SocketSeat> findSocketSeat(@Param("roomId") UUID roomId,
            @Param("userId") UUID userId, @Param("participationId") UUID participationId); // 추가
    record SocketSeat(UUID memberId, boolean cameraAllowed) {
    }
    // ... 기존 메서드 생략
}
```
