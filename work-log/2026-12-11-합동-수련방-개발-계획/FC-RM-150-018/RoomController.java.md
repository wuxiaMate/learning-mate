# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

공지 작성·고정·해제·삭제 API가 성공하면 같은 방의 연결된 멤버에게 조회 갱신을 알린다.

```java
public class RoomController {
    @PostMapping("/{roomId}/notices")
    public ResponseEntity<ApiResponse<RoomNoticeService.Board>> postNotice(@LoginUser UUID userId,
            @PathVariable UUID roomId, @Valid @RequestBody RoomNoticeService.NoticeRequest request) {
        var updated = roomNotices.post(roomId, userId, request);
        signals.notifyChanged(roomId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(updated));
    }
}
```
