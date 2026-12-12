# RoomAdministration.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomAdministration.java)

방을 잠근 뒤 방장과 버전을 확인하고, 정원이 현재 멤버 수보다 작아지는 요청을 차단한다.

```java
public class RoomAdministration {
  @Transactional
  public RoomSummary updateSettings(UUID roomId, UUID actorId, RoomSettingsRequest request) {
    // ... 방장과 버전 검증 생략
    if (request.capacity() < roomDao.countMembers(roomId)) {
      throw new BusinessException(ErrorCode.ROOM_CAPACITY_BELOW_MEMBERS);
    }
    String passwordHash = switch (request.passwordAction()) {
      case KEEP -> room.passwordHash();
      case SET -> passwordEncoder.encode(request.password());
      case REMOVE -> null;
    };
    // ... 저장과 활동 기록 생략
  }
}
```
