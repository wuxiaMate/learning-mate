# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

새 입장 처리 전에 이전 입장의 끊김 유예 만료를 정리한다.

```java
public class RoomController {
  @PostMapping("/{roomId}/participations")
  public ApiResponse<RoomEntry.Participation> join(@LoginUser UUID userId, @PathVariable UUID roomId,
      @Valid @RequestBody RoomJoinRequest request) {
    roomPresence.expireBeforeJoining(roomId, userId); // 추가
    return ApiResponse.ok(roomAdmission.join(roomId, userId, request));
  }
}
```
