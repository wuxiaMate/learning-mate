# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

접속 종료와 멤버십 종료를 별도로 호출한다. 화면에서 보내는 현재 ID가 더 이상 활성 ID와 일치하지 않으면 후속 접속이나 멤버십에 영향을 주지 않는다.

```java
import org.springframework.web.bind.annotation.DeleteMapping;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {
	// ... 기존 API 생략
	@DeleteMapping("/{roomId}/members/me") // 추가
	public ResponseEntity<Void> quit(@LoginUser UUID userId, @PathVariable UUID roomId,
			@RequestParam(required = false) UUID memberId) {
		roomAdministration.quit(roomId, userId, memberId);
		return ResponseEntity.noContent().build();
	}
}
```
