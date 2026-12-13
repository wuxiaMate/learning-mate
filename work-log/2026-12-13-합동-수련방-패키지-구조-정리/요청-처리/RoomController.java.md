# RoomController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/controller/RoomController.java) · [전체 변경 기록](../README.md)

수련방 HTTP 요청을 서비스에 전달하고 응답을 반환한다. 방 목록과 초대, 공지, 활동, 방장 이양에 쓰던 중첩 타입을 독립 DTO로 연결했다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomController.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.controller;

import java.util.List;
import java.util.UUID;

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

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.dto.RoomSeatChoice;
import com.wuxiamate.room.dto.request.RoomCreateRequest;
import com.wuxiamate.room.dto.request.RoomHostTransferRequest;
import com.wuxiamate.room.dto.request.RoomJoinRequest;
import com.wuxiamate.room.dto.request.RoomNoticePinRequest;
import com.wuxiamate.room.dto.request.RoomNoticeRequest;
import com.wuxiamate.room.dto.request.RoomReplyRequest;
import com.wuxiamate.room.dto.request.RoomSeatUpdateRequest;
import com.wuxiamate.room.dto.request.RoomSettingsRequest;
import com.wuxiamate.room.dto.response.RoomActivityPage;
import com.wuxiamate.room.dto.response.RoomDirectory;
import com.wuxiamate.room.dto.response.RoomEntry;
import com.wuxiamate.room.dto.response.RoomHostTransferResult;
import com.wuxiamate.room.dto.response.RoomInvite;
import com.wuxiamate.room.dto.response.RoomNoticeBoard;
import com.wuxiamate.room.dto.response.RoomSnapshot;
import com.wuxiamate.room.dto.response.RoomSummary;
import com.wuxiamate.room.enums.RoomCategory;
import com.wuxiamate.room.service.RoomActivityService;
import com.wuxiamate.room.service.RoomAdministration;
import com.wuxiamate.room.service.RoomAdmission;
import com.wuxiamate.room.service.RoomInviteService;
import com.wuxiamate.room.service.RoomNoticeService;
import com.wuxiamate.room.service.RoomService;
import com.wuxiamate.room.service.RoomSnapshotService;
import com.wuxiamate.room.websocket.RoomPresence;
import com.wuxiamate.room.websocket.RoomSignalHandler;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {
	// ... 기존 구현 생략
	private final RoomDao roomDao;
	private final RoomService roomService;
	private final RoomAdmission roomAdmission;
	private final RoomPresence roomPresence;
	private final RoomSnapshotService roomSnapshotService;
	private final RoomAdministration roomAdministration;
	private final RoomActivityService roomActivities;
	private final RoomNoticeService roomNotices;
	private final RoomSignalHandler signals;
	private final RoomInviteService roomInviteService;
	// ... 기존 구현 생략
	public ResponseEntity<ApiResponse<RoomDirectory>> list(@LoginUser UUID userId,
			@RequestParam(required = false) RoomCategory category, @RequestParam(defaultValue = "") String q) {
		List<RoomSummary> rooms = roomDao.list(userId, category, q.strip());
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new RoomDirectory(rooms, rooms.size(),
						roomDao.findActiveParticipation(userId).map(RoomDao.ActiveParticipation::roomId).orElse(null))));
	}
	// ... 기존 구현 생략
	public ApiResponse<RoomHostTransferResult> transferHost(@LoginUser UUID userId,
			@PathVariable UUID roomId, @Valid @RequestBody RoomHostTransferRequest request) {
		var updated = roomAdministration.transferHost(roomId, userId, request);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(updated);
	}
	// ... 기존 구현 생략
}
```
