# RoomNoticeService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomNoticeService.java)

방을 잠근 상태에서 방장 권한과 공지 버전을 확인한다. 공지 등록과 활동 기록은 같은 트랜잭션으로 저장한다.

```java
public class RoomNoticeService {
    @Transactional
    public Board post(UUID roomId, UUID userId, NoticeRequest request) {
        var member = lockHost(roomId, userId);
        Instant now = appTime.now().truncatedTo(ChronoUnit.MICROS);
        roomDao.insertNotice(UUID.randomUUID(), roomId, member.id(), request.text().strip(), false, now);
        roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "NOTICE_POSTED", now);
        return board(roomId, userId);
    }

    @Transactional
    public Board pin(UUID roomId, UUID userId, UUID noticeId, PinRequest request) {
        lockHost(roomId, userId);
        verifyVersion(roomId, noticeId, request.version());
        roomDao.updateNoticePin(noticeId, request.pinned(), appTime.now());
        return board(roomId, userId);
    }
}
```
