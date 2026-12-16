# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

인증된 방 생성 요청에 201과 생성한 방의 카드 데이터를 반환한다.

```java
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {
	// ... 목록 API 생략
	@PostMapping // 추가
	public ResponseEntity<ApiResponse<RoomSummary>> create(@LoginUser UUID userId,
			@Valid @RequestBody RoomCreateRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(roomService.create(userId, request)));
	}
	// ... 기존 구현 생략
}
```
