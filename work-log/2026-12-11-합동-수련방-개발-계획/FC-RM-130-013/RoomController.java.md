# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

저장 이후 같은 방 소켓에 변경 사실을 보낸다.

```java
public class RoomController {
  @PatchMapping("/{roomId}")
  public ApiResponse<RoomSummary> updateSettings(@LoginUser UUID userId, @PathVariable UUID roomId,
      @Valid @RequestBody RoomSettingsRequest request) {
    RoomSummary updated = roomAdministration.updateSettings(roomId, userId, request);
    signals.notifyChanged(roomId);
    return ApiResponse.ok(updated);
  }
}
```
