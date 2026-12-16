# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

같은 방의 활동을 최근순으로 조회하는 API를 제공한다.

```java
public class RoomController {
  @GetMapping("/{roomId}/activities")
  public ResponseEntity<ApiResponse<RoomActivityService.Page>> activity(@LoginUser UUID userId,
      @PathVariable UUID roomId, @RequestParam(required = false) UUID beforeId,
      @RequestParam(defaultValue = "20") int size) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore())
        .body(ApiResponse.ok(roomActivities.recent(roomId, userId, beforeId, size)));
  }
}
```
