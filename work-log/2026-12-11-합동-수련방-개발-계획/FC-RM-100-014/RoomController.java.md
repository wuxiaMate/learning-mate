# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

인증 사용자에게 카테고리별 방 목록과 합계를 반환한다.

```java
import com.wuxiamate.global.annotation.LoginUser;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {
	private final RoomDao roomDao;

	@GetMapping // 추가
	public ResponseEntity<ApiResponse<Directory>> list(@LoginUser UUID userId,
			@RequestParam(required = false) RoomCategory category) {
		List<RoomSummary> rooms = roomDao.list(userId, category);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new Directory(rooms, rooms.size())));
	}
	// ... 기존 구현 생략
}
```
