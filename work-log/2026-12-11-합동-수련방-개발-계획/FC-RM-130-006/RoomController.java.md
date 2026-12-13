# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

현재 사용자가 자신이 있는 방의 위임을 요청하는 API를 연다.

```java
import org.springframework.web.bind.annotation.PutMapping;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {
	// ... 기존 API 생략
	@PutMapping("/{roomId}/host") // 추가
	public ApiResponse<RoomAdministration.HostTransferResult> transferHost(@LoginUser UUID userId,
			@PathVariable UUID roomId, @Valid @RequestBody RoomAdministration.HostTransferRequest request) {
		return ApiResponse.ok(roomAdministration.transferHost(roomId, userId, request));
	}
}
```
