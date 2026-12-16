# RoomNoticeService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomNoticeService.java)

공지가 속한 방의 멤버만 답변을 달 수 있다. 삭제는 작성 당시 멤버에 연결된 계정과 현재 방장 권한을 확인한다. 작성자가 재가입해도 자기 답변을 삭제할 수 있다.

```java
public class RoomNoticeService {
    @Transactional
    public Board deleteReply(UUID roomId, UUID userId, UUID noticeId, UUID replyId) {
        var room = lockOpenRoom(roomId);
        roomDao.findMember(roomId, userId).orElseThrow(RoomNoticeService::notFound);
        var reply = roomDao.findReplyAuthor(roomId, noticeId, replyId).orElseThrow(RoomNoticeService::notFound);
        if (!userId.equals(room.hostId()) && !userId.equals(reply.authorUserId())) {
            throw new BusinessException(ErrorCode.ROOM_REPLY_DELETE_FORBIDDEN);
        }
        roomDao.hideNoticeReply(reply.id(), appTime.now());
        return board(roomId, userId);
    }
}
```
