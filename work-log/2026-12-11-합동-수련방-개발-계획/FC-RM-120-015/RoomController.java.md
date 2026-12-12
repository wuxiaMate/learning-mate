# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

로그인 사용자가 방 준비를 조회하고 참가를 요청하는 진입점을 연결한다.

```java
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {
	// ... 목록·생성·입장 준비 조회 생략
	@PostMapping("/{roomId}/participations") // 추가
	public ApiResponse<RoomEntry.Participation> join(@LoginUser UUID userId, @PathVariable UUID roomId,
			@Valid @RequestBody RoomJoinRequest request) {
		return ApiResponse.ok(roomAdmission.join(roomId, userId, request));
	}
	// ... 기존 구현 생략
}
```
