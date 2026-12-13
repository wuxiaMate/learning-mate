# RoomAdministration.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomAdministration.java)

후보 계정과 방을 잠근 뒤 후보의 최근 입장과 기존 방장의 미접속을 재확인한다. 방장 변경과 활동을 함께 저장한다.

```java
public class RoomAdministration {
    @Transactional
    public boolean delegateInactiveHost(UUID roomId, UUID candidateId, Instant cutoff) {
        // ... 계정과 방 잠금 및 자격 재확인 생략
        var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
        roomDao.updateHost(roomId, candidateId, now);
        roomDao.insertHostChanged(UUID.randomUUID(), roomId, room.hostId(), memberId, "INACTIVE", now);
        return true;
    }
}
```
