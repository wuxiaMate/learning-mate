# RoomService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomService.java)

방 생성 시 선택한 첫 공지를 고정하고 공지 등록 활동을 기록한다.

```java
public class RoomService {
    @Transactional
    public RoomSummary create(UUID userId, RoomCreateRequest request) {
        // ... 방과 방장 멤버 저장 생략
        roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "ROOM_CREATED", now);
        String notice = nullableText(request.firstNotice());
        if (notice != null) {
            roomDao.insertNotice(UUID.randomUUID(), roomId, memberId, notice, true, now);
            roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "NOTICE_POSTED", now);
        }
        return roomDao.findCreated(userId, request.requestKey()).orElseThrow();
    }
}
```
