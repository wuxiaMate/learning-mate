# RoomAdministration.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomAdministration.java)

계정 탈퇴 트랜잭션에 참여해 방마다 접속과 멤버십을 종료하고, 방장이 탈퇴한 열린 방에는 후임을 위임하거나 방을 닫는다.

```java
public class RoomAdministration {
    @Transactional(propagation = Propagation.MANDATORY)
    public void withdrawFromRooms(UUID userId, Instant now) {
        List<UUID> roomIds = roomDao.findActiveRoomIds(userId);
        for (UUID roomId : roomIds) {
            var room = roomDao.lockRoom(roomId).orElseThrow(RoomAdministration::roomNotFound);
            var member = roomDao.findMember(roomId, userId).orElseThrow(RoomAdministration::memberNotFound);
            endPresence(roomId, userId, null, "WITHDRAWN", now);
            roomDao.endMember(member.id(), "WITHDRAWN", now);
            roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "MEMBER_QUIT", now);
            // ... 후임자 잠금·위임 또는 방 닫기 생략
        }
        if (!roomIds.isEmpty()) events.publishEvent(new MembershipsWithdrawn(userId, roomIds));
    }
}
```
