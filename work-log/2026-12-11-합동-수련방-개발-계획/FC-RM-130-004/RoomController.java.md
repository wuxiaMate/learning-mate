# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

인증 세션을 사용해 방 상세 스냅숏을 읽는 HTTP 진입점을 추가했다.

```java
import org.springframework.web.bind.annotation.GetMapping;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {
	// ... 목록·생성 생략
	@GetMapping("/{roomId}") // 추가
	public ResponseEntity<ApiResponse<RoomSnapshot>> snapshot(@LoginUser UUID userId, @PathVariable UUID roomId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomSnapshotService.snapshot(roomId, userId)));
	}
	// ... 입장 API 생략
}
```
