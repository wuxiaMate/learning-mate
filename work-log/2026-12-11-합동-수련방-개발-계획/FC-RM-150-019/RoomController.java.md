# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

방·공지·답변 ID를 받아 변경하고 같은 방 멤버에게 새 조회를 알린다.

```java
public class RoomController {
    @PostMapping("/{roomId}/notices/{noticeId}/replies")
    public ResponseEntity<ApiResponse<RoomNoticeService.Board>> postReply(@LoginUser UUID userId,
            @PathVariable UUID roomId, @PathVariable UUID noticeId,
            @Valid @RequestBody RoomNoticeService.ReplyRequest request) {
        var updated = roomNotices.reply(roomId, userId, noticeId, request);
        signals.notifyChanged(roomId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(updated));
    }
}
```
