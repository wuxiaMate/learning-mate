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

/** 합동 수련방의 탐색·입장·운영·공지 요청 처리 */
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

	// ------------------------------------------------------------
	// 1. 초대 조회와 발급
	// ------------------------------------------------------------

	/** 1. 멤버의 유효한 초대를 캐시 없이 반환, 비멤버는 NOT_FOUND */
	@GetMapping("/{roomId}/invite")
	public ResponseEntity<ApiResponse<RoomInvite>> invite(@LoginUser UUID userId, @PathVariable UUID roomId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomInviteService.current(roomId, userId)));
	}

	/**
	 * 1. 방장 권한 확인 후 초대 재발급, 권한 부족 시 ROOM_HOST_REQUIRED
	 * 2. 같은 방에 변경 알림 후 코드와 만료 시각 반환
	 */
	@PostMapping("/{roomId}/invite")
	public ApiResponse<RoomInvite> issue(@LoginUser UUID userId, @PathVariable UUID roomId) {
		var invite = roomInviteService.issue(roomId, userId);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(invite);
	}

	/**
	 * 1. 입력 코드로 공개 방 정보 조회, 만료·형식 오류 시 NOT_FOUND
	 * 2. 캐시 저장 없이 결과 반환
	 */
	@GetMapping("/invite")
	public ResponseEntity<ApiResponse<RoomSummary>> resolve(@LoginUser UUID userId, @RequestParam String code) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomInviteService.resolve(code, userId)));
	}

	// ------------------------------------------------------------
	// 2. 방 탐색과 생성
	// ------------------------------------------------------------

	/** 1. 로그인 회원의 검색 조건으로 공개 방 목록 조회 후 캐시 없이 반환 */
	@GetMapping
	public ResponseEntity<ApiResponse<RoomDirectory>> list(@LoginUser UUID userId,
			@RequestParam(required = false) RoomCategory category, @RequestParam(defaultValue = "") String q) {
		List<RoomSummary> rooms = roomDao.list(userId, category, q.strip());
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new RoomDirectory(rooms, rooms.size(),
						roomDao.findActiveParticipation(userId).map(RoomDao.ActiveParticipation::roomId).orElse(null))));
	}

	/**
	 * 1. 생성 요청 검증 후 방과 방장 등록 위임, 입력 오류 시 VALIDATION_FAILED
	 * 2. 생성한 방 요약을 201로 반환
	 */
	@PostMapping
	public ResponseEntity<ApiResponse<RoomSummary>> create(@LoginUser UUID userId,
			@Valid @RequestBody RoomCreateRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(roomService.create(userId, request)));
	}

	// ------------------------------------------------------------
	// 3. 입장과 운영
	// ------------------------------------------------------------

	/** 1. 입장 권한 확인 후 좌석과 공지 현황을 캐시 없이 반환, 접근 불가 시 NOT_FOUND */
	@GetMapping("/{roomId}")
	public ResponseEntity<ApiResponse<RoomSnapshot>> snapshot(@LoginUser UUID userId, @PathVariable UUID roomId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomSnapshotService.snapshot(roomId, userId)));
	}

	/** 1. 열려 있는 방의 멤버십과 입장 설정 조회, 없는 방은 NOT_FOUND */
	@GetMapping("/{roomId}/entry")
	public ResponseEntity<ApiResponse<RoomEntry>> entry(@LoginUser UUID userId, @PathVariable UUID roomId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.ok(roomAdmission.entry(roomId, userId)));
	}

	/** 1. 현재 입장 상태와 암호·좌석 설정 확인 후 참여 정보 반환, 다른 방 입장 중이면 ROOM_ALREADY_PRESENT */
	@PostMapping("/{roomId}/participations")
	public ApiResponse<RoomEntry.Participation> join(@LoginUser UUID userId, @PathVariable UUID roomId,
			@Valid @RequestBody RoomJoinRequest request) {
		roomPresence.expireBeforeJoining(roomId, userId);
		return ApiResponse.ok(roomAdmission.join(roomId, userId, request));
	}

	/**
	 * 1. 방장 설정 변경과 버전 검사, 충돌 시 CONCURRENT_MODIFICATION
	 * 2. 변경 알림 후 최신 요약 반환
	 */
	@PatchMapping("/{roomId}")
	public ApiResponse<RoomSummary> updateSettings(@LoginUser UUID userId, @PathVariable UUID roomId,
			@Valid @RequestBody RoomSettingsRequest request) {
		RoomSummary updated = roomAdministration.updateSettings(roomId, userId, request);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(updated);
	}

	/**
	 * 1. 대상 멤버에게 방장 위임, 대상이 없으면 ROOM_MEMBER_NOT_FOUND
	 * 2. 방에 변경 알림 후 위임 결과 반환
	 */
	@PutMapping("/{roomId}/host")
	public ApiResponse<RoomHostTransferResult> transferHost(@LoginUser UUID userId,
			@PathVariable UUID roomId, @Valid @RequestBody RoomHostTransferRequest request) {
		var updated = roomAdministration.transferHost(roomId, userId, request);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(updated);
	}

	/** 1. 지정 참여 종료 후 같은 방에 갱신 알림과 204 반환 */
	@DeleteMapping("/{roomId}/participations/me")
	public ResponseEntity<Void> leave(@LoginUser UUID userId, @PathVariable UUID roomId,
			@RequestParam(required = false) UUID participationId) {
		roomAdministration.leave(roomId, userId, participationId);
		signals.notifyChanged(roomId);
		return ResponseEntity.noContent().build();
	}

	/**
	 * 1. 좌석 갱신 후 영상 표시 허용 여부를 소켓에 전달
	 * 2. 변경된 입장 정보 반환, 동의 누락 시 ROOM_VIDEO_CONSENT_REQUIRED
	 */
	@PatchMapping("/{roomId}/members/me")
	public ApiResponse<RoomEntry.Participation> updateSeat(@LoginUser UUID userId, @PathVariable UUID roomId,
			@Valid @RequestBody RoomSeatUpdateRequest request) {
		RoomEntry.Participation updated = roomAdmission.updateSeat(roomId, userId, request);
		signals.notifySeatChanged(roomId, updated.entry().member().id(), updated.displayMode() == RoomSeatChoice.Mode.CAMERA);
		return ApiResponse.ok(updated);
	}

	/** 1. 멤버십 종료 후 변경 알림과 204 반환, 위임이 필요한 방장은 ROOM_HOST_TRANSFER_REQUIRED */
	@DeleteMapping("/{roomId}/members/me")
	public ResponseEntity<Void> quit(@LoginUser UUID userId, @PathVariable UUID roomId,
			@RequestParam(required = false) UUID memberId) {
		roomAdministration.quit(roomId, userId, memberId);
		signals.notifyChanged(roomId);
		return ResponseEntity.noContent().build();
	}

	// ------------------------------------------------------------
	// 4. 공지·답글과 활동
	// ------------------------------------------------------------

	/** 1. 멤버에게 공지와 답글을 캐시 없이 반환, 비멤버는 NOT_FOUND */
	@GetMapping("/{roomId}/notices")
	public ResponseEntity<ApiResponse<RoomNoticeBoard>> notices(@LoginUser UUID userId,
			@PathVariable UUID roomId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomNotices.board(roomId, userId)));
	}

	/** 1. 방장의 새 공지 등록 후 갱신된 게시판 반환 */
	@PostMapping("/{roomId}/notices")
	public ResponseEntity<ApiResponse<RoomNoticeBoard>> postNotice(@LoginUser UUID userId,
			@PathVariable UUID roomId, @Valid @RequestBody RoomNoticeRequest request) {
		var updated = roomNotices.post(roomId, userId, request);
		signals.notifyChanged(roomId);
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(updated));
	}

	/** 1. 공지 버전 검증 후 고정 상태 변경, 충돌 시 CONCURRENT_MODIFICATION */
	@PatchMapping("/{roomId}/notices/{noticeId}")
	public ApiResponse<RoomNoticeBoard> pinNotice(@LoginUser UUID userId, @PathVariable UUID roomId,
			@PathVariable UUID noticeId, @Valid @RequestBody RoomNoticePinRequest request) {
		var updated = roomNotices.pin(roomId, userId, noticeId, request);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(updated);
	}

	/** 1. 방장 권한과 버전 검증 후 공지를 숨기고 게시판 반환 */
	@DeleteMapping("/{roomId}/notices/{noticeId}")
	public ApiResponse<RoomNoticeBoard> deleteNotice(@LoginUser UUID userId, @PathVariable UUID roomId,
			@PathVariable UUID noticeId, @RequestParam int version) {
		var updated = roomNotices.delete(roomId, userId, noticeId, version);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(updated);
	}

	/** 1. 참여 멤버가 작성한 답글 등록 후 게시판 반환 */
	@PostMapping("/{roomId}/notices/{noticeId}/replies")
	public ResponseEntity<ApiResponse<RoomNoticeBoard>> postReply(@LoginUser UUID userId,
			@PathVariable UUID roomId, @PathVariable UUID noticeId,
			@Valid @RequestBody RoomReplyRequest request) {
		var updated = roomNotices.reply(roomId, userId, noticeId, request);
		signals.notifyChanged(roomId);
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(updated));
	}

	/** 1. 답글 삭제 후 게시판 반환, 권한이 없으면 ROOM_REPLY_DELETE_FORBIDDEN */
	@DeleteMapping("/{roomId}/notices/{noticeId}/replies/{replyId}")
	public ApiResponse<RoomNoticeBoard> deleteReply(@LoginUser UUID userId, @PathVariable UUID roomId,
			@PathVariable UUID noticeId, @PathVariable UUID replyId) {
		var updated = roomNotices.deleteReply(roomId, userId, noticeId, replyId);
		signals.notifyChanged(roomId);
		return ApiResponse.ok(updated);
	}

	/** 1. 기준점 이전 멤버 활동 조회, 범위를 벗어난 개수는 VALIDATION_FAILED */
	@GetMapping("/{roomId}/activities")
	public ResponseEntity<ApiResponse<RoomActivityPage>> activity(@LoginUser UUID userId,
			@PathVariable UUID roomId, @RequestParam(required = false) UUID beforeId,
			@RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(roomActivities.recent(roomId, userId, beforeId, size)));
	}
}
