package com.wuxiamate.room.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.room.dto.RoomSeatChoice;
import com.wuxiamate.room.dto.response.RoomActivityPage;
import com.wuxiamate.room.dto.response.RoomEntry;
import com.wuxiamate.room.dto.response.RoomInvite;
import com.wuxiamate.room.dto.response.RoomNoticeBoard;
import com.wuxiamate.room.dto.response.RoomSnapshot;
import com.wuxiamate.room.dto.response.RoomSummary;
import com.wuxiamate.room.enums.RoomCategory;

/** 수련방·멤버십·참여 이력과 공지의 저장 및 잠금 */
@Mapper
public interface RoomDao {
	// ------------------------------------------------------------
	// 1. 공개 목록과 초대
	// ------------------------------------------------------------

	/** 1. 검색어와 분류 등 조회 조건에 맞는 공개 방 요약 목록 반환 */
	List<RoomSummary> list(@Param("viewerId") UUID viewerId, @Param("category") RoomCategory category,
			@Param("query") String query, @Param("joined") boolean joined);

	/** 1. 방의 기존 초대 코드를 새 코드와 만료 시각으로 교체 */
	void saveInvite(@Param("roomId") UUID roomId, @Param("code") String code, @Param("expiresAt") Instant expiresAt);

	/** 1. 기준 시각에 유효한 초대 정보 조회 */
	Optional<RoomInvite> findInvite(@Param("roomId") UUID roomId, @Param("now") Instant now);

	/** 1. 초대 코드와 유효 기간으로 입장 전 방 요약 조회 */
	Optional<RoomSummary> resolveInvite(@Param("viewerId") UUID viewerId, @Param("code") String code,
			@Param("now") Instant now);

	// ------------------------------------------------------------
	// 2. 방 생성과 조회
	// ------------------------------------------------------------

	/** 1. 생성자와 요청 키로 이미 생성한 방 조회 */
	Optional<RoomSummary> findCreated(@Param("viewerId") UUID viewerId, @Param("requestKey") UUID requestKey);

	/** 1. 초기 설정과 요청 키를 포함한 방 생성 */
	void insertRoom(Creation room);

	/** 1. 생성자를 첫 멤버이자 방장으로 등록 */
	void insertHostMember(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("userId") UUID userId,
			@Param("nickname") String nickname, @Param("now") Instant now);

	/** 1. 작성 멤버와 공지 본문·고정 상태 저장 */
	void insertNotice(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("memberId") UUID memberId,
			@Param("body") String body, @Param("pinned") boolean pinned, @Param("now") Instant now);

	/** 1. 방별 활동 종류와 발생 시각 기록 */
	void insertActivity(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("userId") UUID userId,
			@Param("type") String type, @Param("now") Instant now);

	/** 1. 회원의 가입 상태를 포함한 방 요약 조회 */
	Optional<RoomSummary> findSummary(@Param("roomId") UUID roomId, @Param("viewerId") UUID viewerId);

	// ------------------------------------------------------------
	// 3. 좌석과 수련
	// ------------------------------------------------------------

	/** 1. 방별 좌석 표시와 입장 상태 조회 */
	List<RoomSnapshot.Seat> listSeats(@Param("roomId") UUID roomId, @Param("viewerId") UUID viewerId,
			@Param("from") Instant from, @Param("to") Instant to);

	/** 1. 방 입장자의 진행 중 수련 일괄 조회 */
	List<LiveSession> listLiveSessions(UUID roomId);

	/** 1. 수련별 경과 계산에 필요한 상태 이벤트 조회 */
	List<SessionEvent> listLiveEvents(UUID roomId);

	/** 1. 앱 접속 여부를 대조할 멤버별 회원 식별자 조회 */
	List<MemberUser> listMemberUsers(UUID roomId);

	/** 방 멤버와 회원 계정의 연결 */
	record MemberUser(UUID memberId, UUID userId) {
	}

	/** 입장자의 진행 중인 수련 정보 */
	record LiveSession(UUID memberId, UUID sessionId, Instant lastSeenAt) {
	}

	// ------------------------------------------------------------
	// 4. 공지와 답글
	// ------------------------------------------------------------

	/** 1. 최신 공개 공지 조회 */
	Optional<String> findLatestNotice(UUID roomId);

	/** 1. 고정 공지 조회 */
	Optional<String> findPinnedNotice(UUID roomId);

	/** 1. 표시 가능한 공지 목록 조회 */
	List<NoticeRow> listNotices(UUID roomId);

	/** 1. 공지에 연결할 답글 일괄 조회 */
	List<RoomNoticeBoard.Reply> listNoticeReplies(@Param("roomId") UUID roomId, @Param("viewerId") UUID viewerId);

	/** 1. 방 소속 공지의 변경 버전 조회 */
	Optional<Integer> findNoticeVersion(@Param("roomId") UUID roomId, @Param("id") UUID id);

	/** 1. 공지 고정 여부와 변경 버전 갱신 */
	void updateNoticePin(@Param("id") UUID id, @Param("pinned") boolean pinned, @Param("now") Instant now);

	/** 1. 공지를 목록에서 제외하고 삭제 시각 기록 */
	void hideNotice(@Param("id") UUID id, @Param("now") Instant now);

	/** 1. 대상 공지에 멤버 답글 저장 */
	void insertNoticeReply(@Param("id") UUID id, @Param("noticeId") UUID noticeId, @Param("memberId") UUID memberId,
			@Param("body") String body, @Param("now") Instant now);

	/** 1. 방·공지·답글의 소속을 확인하고 작성자 반환 */
	Optional<ReplyAuthor> findReplyAuthor(@Param("roomId") UUID roomId,
			@Param("noticeId") UUID noticeId, @Param("id") UUID id);

	/** 1. 답글을 목록에서 제외하고 삭제 시각 기록 */
	void hideNoticeReply(@Param("id") UUID id, @Param("now") Instant now);

	// ------------------------------------------------------------
	// 5. 연결 상태와 활동 이력
	// ------------------------------------------------------------

	/** 1. 방과 참여·회원 식별자가 일치하는 연결 좌석 조회 */
	Optional<SocketSeat> findSocketSeat(@Param("roomId") UUID roomId,
			@Param("userId") UUID userId, @Param("participationId") UUID participationId);

	/** 소켓 연결 자격과 영상 허용 상태 */
	record SocketSeat(UUID memberId, boolean cameraAllowed) {
	}

	/** 1. 기준 시각보다 오래된 미종료 입장 조회 */
	List<EntryRef> findEntriesOlderThan(@Param("cutoff") Instant cutoff);

	/** 1. 마지막 퇴장 사유 조회 */
	Optional<String> findLastLeaveReason(@Param("roomId") UUID roomId, @Param("userId") UUID userId);

	/** 재접속이 끊긴 참여의 종료 식별자 */
	record EntryRef(UUID id, UUID roomId, UUID userId) {
	}

	/** 1. 보관 기한이 지난 활동 기록 삭제 */
	void deleteActivitiesBefore(@Param("cutoff") Instant cutoff);

	/** 1. 같은 방의 활동 식별자로 다음 조회 기준점 확인 */
	Optional<ActivityKey> activityKey(@Param("roomId") UUID roomId, @Param("id") UUID id);

	/** 1. 정렬 키 이전의 활동을 지정한 개수까지 조회 */
	List<RoomActivityPage.Item> listActivities(@Param("roomId") UUID roomId,
			@Param("before") ActivityKey before, @Param("limit") int limit);

	// ------------------------------------------------------------
	// 6. 방과 멤버십 잠금
	// ------------------------------------------------------------

	/** 1. 방 식별자로 운영 정보 조회 */
	Optional<RoomRow> findRoom(UUID roomId);

	/** 1. 방의 변경 권한 확인과 쓰기를 위해 행 잠금 */
	Optional<RoomRow> lockRoom(UUID roomId);

	/** 1. 해당 방에서 유효한 회원 멤버십 조회 */
	Optional<RoomEntry.Member> findMember(@Param("roomId") UUID roomId, @Param("userId") UUID userId);

	/** 1. 해당 방에서 끝나지 않은 회원의 참여 조회 */
	Optional<ActiveParticipation> findActiveParticipation(@Param("roomId") UUID roomId, @Param("userId") UUID userId);

	/** 1. 회원이 지금 입장해 있는 방 식별자를 입장 순으로 조회 */
	List<UUID> findPresentRoomIds(UUID userId);

	/** 1. 방의 현재 멤버 수 집계 */
	int countMembers(UUID roomId);

	/** 1. 회원이 가입 중인 방 식별자 목록 조회 */
	List<UUID> findActiveRoomIds(UUID userId);

	/** 1. 탈퇴 회원을 제외한 방장 승계 대상 조회 */
	Optional<WithdrawalSuccessor> pickWithdrawalSuccessor(UUID roomId);

	/** 1. 영구 삭제 대상 회원의 참여 이력 정리 */
	void deleteUserParticipations(UUID userId);

	/** 1. 영구 삭제 대상 회원의 멤버십 정리 */
	void deleteUserMemberships(UUID userId);

	/** 탈퇴 방장의 위임 후보 */
	record WithdrawalSuccessor(UUID id, UUID userId) {
	}

	// ------------------------------------------------------------
	// 7. 멤버 등록과 참여
	// ------------------------------------------------------------

	/** 1. 신규 멤버의 별명과 좌석 설정 저장 */
	void insertMember(NewMember member);

	/** 1. 기존 멤버의 별명·상태·표시 설정 갱신 */
	void updateMemberSeat(@Param("id") UUID id, @Param("nickname") String nickname,
			@Param("statusMessage") String statusMessage, @Param("displayMode") RoomSeatChoice.Mode displayMode,
			@Param("petLook") RoomSeatChoice.PetLook petLook, @Param("now") Instant now);

	/** 1. 멤버의 최근 활동 시각 갱신 */
	void touchMember(@Param("id") UUID id, @Param("now") Instant now);

	/** 1. 새 입장과 영상 공유 동의 시각 저장 */
	void insertParticipation(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("userId") UUID userId,
			@Param("memberId") UUID memberId, @Param("consentedAt") Instant consentedAt, @Param("now") Instant now);

	// ------------------------------------------------------------
	// 8. 방장 위임과 탈퇴
	// ------------------------------------------------------------

	/** 1. 위임 대상 멤버의 사용자 식별자 조회 */
	Optional<UUID> findTargetUser(@Param("roomId") UUID roomId, @Param("memberId") UUID memberId);

	/** 1. 위임 대상 사용자 행 잠금 */
	Optional<UUID> lockTargetUser(@Param("roomId") UUID roomId, @Param("memberId") UUID memberId);

	/** 1. 기준 시각 이후 방장 활동이 없는 방 목록 조회 */
	List<UUID> findInactiveHostRooms(@Param("cutoff") Instant cutoff);

	/** 1. 위임 직전 방장 비활성 조건 재확인 */
	boolean isHostInactive(@Param("roomId") UUID roomId, @Param("cutoff") Instant cutoff);

	/** 1. 최근 활동한 방장 위임 후보 조회 */
	List<UUID> findRecentHostCandidates(@Param("roomId") UUID roomId, @Param("cutoff") Instant cutoff);

	/** 1. 활동 시간 조건을 만족하는 멤버 조회 */
	Optional<UUID> findRecentMember(@Param("roomId") UUID roomId, @Param("userId") UUID userId,
			@Param("cutoff") Instant cutoff);

	/** 1. 방장 변경 및 방 버전 갱신 */
	void updateHost(@Param("roomId") UUID roomId, @Param("hostId") UUID hostId, @Param("now") Instant now);

	/** 1. 방장 변경 활동 기록 */
	void insertHostChanged(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("userId") UUID userId,
			@Param("memberId") UUID memberId, @Param("reason") String reason, @Param("now") Instant now);

	/** 1. 미종료 입장에만 퇴장 사유와 시각 기록 */
	int endParticipation(@Param("id") UUID id, @Param("reason") String reason, @Param("now") Instant now);

	/** 1. 유효한 멤버십 종료 */
	void endMember(@Param("id") UUID id, @Param("reason") String reason, @Param("now") Instant now);

	/** 1. 방의 종료 상태와 시각 반영 */
	void closeRoom(@Param("roomId") UUID roomId, @Param("now") Instant now);

	/** 1. 방장 설정과 변경 버전 저장 */
	void updateSettings(SettingsUpdate settings);

	/** 방 설정 저장에 필요한 정규화된 값 */
	record SettingsUpdate(UUID roomId, String name, RoomCategory category, int goalMinutes, int capacity,
			String description, String nicknameRule, String passwordHash, Instant now) {
	}

	/** 1. 현재 참여의 영상 동의 시각 갱신 */
	void updateParticipationConsent(@Param("id") UUID id, @Param("consentedAt") Instant consentedAt);

	/** 권한 검사와 동시 변경 검증용 방 행 */
	record RoomRow(UUID id, UUID hostId, int capacity, String passwordHash, String nicknameRule, String status,
			int version) {
	}

	/** 현재 입장한 방과 참여 식별 정보 */
	record ActiveParticipation(UUID id, UUID roomId, Instant videoConsentedAt) {
	}

	/** 최초 등록할 방 멤버 정보 */
	record NewMember(UUID id, UUID roomId, UUID userId, String nickname, String statusMessage,
			RoomSeatChoice.Mode displayMode, RoomSeatChoice.PetLook petLook, Instant now) {
	}

	/** 방과 생성 요청의 저장 값 */
	record Creation(UUID id, UUID hostId, UUID requestKey, String name, RoomCategory category, int goalMinutes,
			int capacity, String passwordHash, String description, String nicknameRule, Instant now) {
	}

	/** 활동 정렬 및 페이지 경계 키 */
	record ActivityKey(UUID id, Instant occurredAt) {
	}

	/** 답글 삭제 권한 확인용 작성자 */
	record ReplyAuthor(UUID id, UUID authorUserId) {
	}

	/** 답글 결합 전의 공지 조회 결과 */
	record NoticeRow(UUID id, String author, String text, boolean pinned, Instant createdAt, int version) {
	}
}
