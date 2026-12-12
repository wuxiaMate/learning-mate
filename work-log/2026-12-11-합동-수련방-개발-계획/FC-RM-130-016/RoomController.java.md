# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

자리 설정 저장 후 같은 방 소켓에 변경을 알린다.

```java
public class RoomController {
  @PatchMapping("/{roomId}/members/me")
  public ApiResponse<RoomEntry.Participation> updateSeat(@LoginUser UUID userId, @PathVariable UUID roomId,
      @Valid @RequestBody RoomSeatUpdateRequest request) {
    RoomEntry.Participation updated = roomAdmission.updateSeat(roomId, userId, request);
    signals.notifySeatChanged(roomId, updated.entry().member().id(), updated.displayMode() == RoomSeatChoice.Mode.CAMERA);
    return ApiResponse.ok(updated);
  }
}
```
