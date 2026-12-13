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

	@GetMapping("/{roomId}/invite")
	public ResponseEntity<ApiResponse<RoomInvite>> invite(@LoginUser UUID userId, @PathVariable UUID roomId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomInviteService.current(roomId, userId)));
	}

	@PostMapping("/{roomId}/invite")
	public ApiResponse<RoomInvite> issue(@LoginUser UUID userId, @PathVariable UUID roomId) {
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
	public ResponseEntity<ApiResponse<RoomDirectory>> list(@LoginUser UUID userId,
			@RequestParam(required = false) RoomCategory category, @RequestParam(defaultValue = "") String q) {
		List<RoomSummary> rooms = roomDao.list(userId, category, q.strip());
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new RoomDirectory(rooms, rooms.size(),
						roomDao.findActiveParticipation(userId).map(RoomDao.ActiveParticipation::roomId).orElse(null))));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<RoomSummary>> create(@LoginUser UUID userId,
			@Valid @RequestBody RoomCreateRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(roomService.create(userId, request)));
	}

	@GetMapping("/{roomId}")
	public ResponseEntity<ApiResponse<RoomSnapshot>> snapshot(@LoginUser UUID userId, @PathVariable UUID roomId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomSnapshotService.snapshot(roomId, userId)));
	}

	@GetMapping("/{roomId}/entry")
	public ResponseEntity<ApiResponse<RoomEntry>> entry(@LoginUser UUID userId, @PathVariable UUID roomId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.ok(roomAdmission.entry(roomId, userId)));
	}

	@PostMapping("/{roomId}/participations")
	public ApiResponse<RoomEntry.Participation> join(@LoginUser UUID userId, @PathVariable UUID roomId,
			@Valid @RequestBody RoomJoinRequest request) {
		roomPresence.expireBeforeJoining(roomId, userId);
		return ApiResponse.ok(roomAdmission.join(roomId, userId, request));
	}

	@PatchMapping("/{roomId}")
	public ApiResponse<RoomSummary> updateSettings(@LoginUser UUID userId, @PathVariable UUID roomId,
			@Valid @RequestBody RoomSettingsRequest request) {
		RoomSummary updated = roomAdministration.updateSettings(roomId, userId, request);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(updated);
	}

	@PutMapping("/{roomId}/host")
	public ApiResponse<RoomHostTransferResult> transferHost(@LoginUser UUID userId,
			@PathVariable UUID roomId, @Valid @RequestBody RoomHostTransferRequest request) {
		var updated = roomAdministration.transferHost(roomId, userId, request);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(updated);
	}

	@DeleteMapping("/{roomId}/participations/me")
	public ResponseEntity<Void> leave(@LoginUser UUID userId, @PathVariable UUID roomId,
			@RequestParam(required = false) UUID participationId) {
		roomAdministration.leave(roomId, userId, participationId);
		signals.notifyChanged(roomId);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{roomId}/members/me")
	public ApiResponse<RoomEntry.Participation> updateSeat(@LoginUser UUID userId, @PathVariable UUID roomId,
			@Valid @RequestBody RoomSeatUpdateRequest request) {
		RoomEntry.Participation updated = roomAdmission.updateSeat(roomId, userId, request);
		signals.notifySeatChanged(roomId, updated.entry().member().id(), updated.displayMode() == RoomSeatChoice.Mode.CAMERA);
		return ApiResponse.ok(updated);
	}

	@DeleteMapping("/{roomId}/members/me")
	public ResponseEntity<Void> quit(@LoginUser UUID userId, @PathVariable UUID roomId,
			@RequestParam(required = false) UUID memberId) {
		roomAdministration.quit(roomId, userId, memberId);
		signals.notifyChanged(roomId);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/{roomId}/notices")
	public ResponseEntity<ApiResponse<RoomNoticeBoard>> notices(@LoginUser UUID userId,
			@PathVariable UUID roomId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomNotices.board(roomId, userId)));
	}

	@PostMapping("/{roomId}/notices")
	public ResponseEntity<ApiResponse<RoomNoticeBoard>> postNotice(@LoginUser UUID userId,
			@PathVariable UUID roomId, @Valid @RequestBody RoomNoticeRequest request) {
		var updated = roomNotices.post(roomId, userId, request);
		signals.notifyChanged(roomId);
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(updated));
	}

	@PatchMapping("/{roomId}/notices/{noticeId}")
	public ApiResponse<RoomNoticeBoard> pinNotice(@LoginUser UUID userId, @PathVariable UUID roomId,
			@PathVariable UUID noticeId, @Valid @RequestBody RoomNoticePinRequest request) {
		var updated = roomNotices.pin(roomId, userId, noticeId, request);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(updated);
	}

	@DeleteMapping("/{roomId}/notices/{noticeId}")
	public ApiResponse<RoomNoticeBoard> deleteNotice(@LoginUser UUID userId, @PathVariable UUID roomId,
			@PathVariable UUID noticeId, @RequestParam int version) {
		var updated = roomNotices.delete(roomId, userId, noticeId, version);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(updated);
	}

	@PostMapping("/{roomId}/notices/{noticeId}/replies")
	public ResponseEntity<ApiResponse<RoomNoticeBoard>> postReply(@LoginUser UUID userId,
			@PathVariable UUID roomId, @PathVariable UUID noticeId,
			@Valid @RequestBody RoomReplyRequest request) {
		var updated = roomNotices.reply(roomId, userId, noticeId, request);
		signals.notifyChanged(roomId);
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(updated));
	}

	@DeleteMapping("/{roomId}/notices/{noticeId}/replies/{replyId}")
	public ApiResponse<RoomNoticeBoard> deleteReply(@LoginUser UUID userId, @PathVariable UUID roomId,
			@PathVariable UUID noticeId, @PathVariable UUID replyId) {
		var updated = roomNotices.deleteReply(roomId, userId, noticeId, replyId);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(updated);
	}

	@GetMapping("/{roomId}/activities")
	public ResponseEntity<ApiResponse<RoomActivityPage>> activity(@LoginUser UUID userId,
			@PathVariable UUID roomId, @RequestParam(required = false) UUID beforeId,
			@RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomActivities.recent(roomId, userId, beforeId, size)));
	}
}
