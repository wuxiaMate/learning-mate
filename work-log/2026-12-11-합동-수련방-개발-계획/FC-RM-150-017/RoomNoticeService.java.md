# RoomNoticeService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomNoticeService.java)

현재 방 멤버의 조회 권한을 확인하고 방 소개와 공지별 답변을 합친다.

```java
@Service
@RequiredArgsConstructor
public class RoomNoticeService {
    @Transactional(readOnly = true)
    public Board board(UUID roomId, UUID userId) {
        var member = roomDao.findMember(roomId, userId).orElseThrow(RoomNoticeService::notFound);
        var room = roomDao.findRoom(roomId).orElseThrow(RoomNoticeService::notFound);
        var summary = roomDao.findSummary(roomId, userId).orElseThrow(RoomNoticeService::notFound);
        // ... 방장 닉네임 및 응답 구성 생략
        var replies = roomDao.listNoticeReplies(roomId).stream().collect(Collectors.groupingBy(Reply::noticeId));
        // ... 기존 응답 구성 생략
    }
}
```
