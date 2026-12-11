# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

세션으로 인증된 공지 조회 API를 제공하며 브라우저 캐시 저장을 막는다.

```java
public class RoomController {
    @GetMapping("/{roomId}/notices")
    public ResponseEntity<ApiResponse<RoomNoticeService.Board>> notices(@LoginUser UUID userId,
            @PathVariable UUID roomId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.ok(roomNotices.board(roomId, userId)));
    }
}
```
