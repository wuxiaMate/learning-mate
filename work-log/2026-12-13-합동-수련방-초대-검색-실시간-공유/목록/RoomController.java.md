# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomController.java)

방 검색, 현재 참여 방 ID, 초대 조회·발급·해석 API를 연결한다. 나가기와 탈퇴 후 다른 참여자에게 상태 변경도 알린다.

## 주요 구현

```java
package com.wuxiamate.room;
// 기존 구현 생략
import java.util.List;
import java.util.UUID;
// 기존 구현 생략
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
// 기존 구현 생략
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
// 기존 구현 생략
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
// 기존 구현 생략
@RestController
// 기존 구현 생략
@RequiredArgsConstructor
public class RoomController {
// 기존 구현 생략
	private final RoomAdministration roomAdministration;
	private final RoomActivityService roomActivities;
	private final RoomNoticeService roomNotices;
	private final RoomSignalHandler signals;
// 수정
	private final RoomInviteService roomInviteService;

	@GetMapping("/{roomId}/invite")
	public ResponseEntity<ApiResponse<RoomInviteService.Invite>> invite(@LoginUser UUID userId, @PathVariable UUID roomId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomInviteService.current(roomId, userId)));
	}

	@PostMapping("/{roomId}/invite")
	public ApiResponse<RoomInviteService.Invite> issue(@LoginUser UUID userId, @PathVariable UUID roomId) {
		var invite = roomInviteService.issue(roomId, userId);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(invite);
	}

	@GetMapping("/invite")
	public ResponseEntity<ApiResponse<RoomSummary>> resolve(@LoginUser UUID userId, @RequestParam String code) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomInviteService.resolve(code, userId)));
	}

	@GetMapping
	public ResponseEntity<ApiResponse<Directory>> list(@LoginUser UUID userId,
// 수정
			@RequestParam(required = false) RoomCategory category, @RequestParam(defaultValue = "") String q) {
		List<RoomSummary> rooms = roomDao.list(userId, category, q.strip());
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
// 수정
				.body(ApiResponse.ok(new Directory(rooms, rooms.size(),
						roomDao.findActiveParticipation(userId).map(RoomDao.ActiveParticipation::roomId).orElse(null))));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<RoomSummary>> create(@LoginUser UUID userId,
// 기존 구현 생략
	@DeleteMapping("/{roomId}/participations/me")
	public ResponseEntity<Void> leave(@LoginUser UUID userId, @PathVariable UUID roomId,
			@RequestParam(required = false) UUID participationId) {
		roomAdministration.leave(roomId, userId, participationId);
// 수정
		signals.notifyChanged(roomId);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{roomId}/members/me")
// 기존 구현 생략
	@DeleteMapping("/{roomId}/members/me")
	public ResponseEntity<Void> quit(@LoginUser UUID userId, @PathVariable UUID roomId,
			@RequestParam(required = false) UUID memberId) {
		roomAdministration.quit(roomId, userId, memberId);
// 수정
		signals.notifyChanged(roomId);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/{roomId}/notices")
// 기존 구현 생략
	public ResponseEntity<ApiResponse<RoomActivityService.Page>> activity(@LoginUser UUID userId,
			@PathVariable UUID roomId, @RequestParam(required = false) UUID beforeId,
			@RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomActivities.recent(roomId, userId, beforeId, size)));
	}

// 수정
	public record Directory(List<RoomSummary> rooms, int totalCount, UUID activeRoomId) {
	}
}
```
