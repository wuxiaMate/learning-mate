# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

수동 위임에도 자동 위임과 동일한 방 갱신 신호를 보내 이미 접속한 멤버의 방장 표시를 갱신한다.

```java
public class RoomController {
    @PutMapping("/{roomId}/host")
    public ApiResponse<RoomAdministration.HostTransferResult> transferHost(@LoginUser UUID userId,
            @PathVariable UUID roomId, @Valid @RequestBody RoomAdministration.HostTransferRequest request) {
        var updated = roomAdministration.transferHost(roomId, userId, request);
        signals.notifyChanged(roomId);
        return ApiResponse.ok(updated);
    }
}
```
