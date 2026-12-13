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

@Mapper
public interface RoomDao {
	List<RoomSummary> list(@Param("viewerId") UUID viewerId, @Param("category") RoomCategory category,
			@Param("query") String query);

	void saveInvite(@Param("roomId") UUID roomId, @Param("code") String code, @Param("expiresAt") Instant expiresAt);

	Optional<RoomInvite> findInvite(@Param("roomId") UUID roomId, @Param("now") Instant now);

	Optional<RoomSummary> resolveInvite(@Param("viewerId") UUID viewerId, @Param("code") String code,
			@Param("now") Instant now);

	Optional<RoomSummary> findCreated(@Param("viewerId") UUID viewerId, @Param("requestKey") UUID requestKey);

	void insertRoom(Creation room);

	void insertHostMember(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("userId") UUID userId,
			@Param("nickname") String nickname, @Param("now") Instant now);

	void insertNotice(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("memberId") UUID memberId,
			@Param("body") String body, @Param("pinned") boolean pinned, @Param("now") Instant now);

	void insertActivity(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("userId") UUID userId,
			@Param("type") String type, @Param("now") Instant now);

	Optional<RoomSummary> findSummary(@Param("roomId") UUID roomId, @Param("viewerId") UUID viewerId);

	List<RoomSnapshot.Seat> listSeats(@Param("roomId") UUID roomId, @Param("viewerId") UUID viewerId,
			@Param("from") Instant from, @Param("to") Instant to);

	List<LiveSession> listLiveSessions(UUID roomId);
	List<SessionEvent> listLiveEvents(UUID roomId);

	record LiveSession(UUID memberId, UUID sessionId, Instant lastSeenAt) {
	}

	Optional<String> findLatestNotice(UUID roomId);

	Optional<String> findPinnedNotice(UUID roomId);

	List<NoticeRow> listNotices(UUID roomId);

	List<RoomNoticeBoard.Reply> listNoticeReplies(@Param("roomId") UUID roomId, @Param("viewerId") UUID viewerId);

	Optional<Integer> findNoticeVersion(@Param("roomId") UUID roomId, @Param("id") UUID id);

	void updateNoticePin(@Param("id") UUID id, @Param("pinned") boolean pinned, @Param("now") Instant now);

	void hideNotice(@Param("id") UUID id, @Param("now") Instant now);

	void insertNoticeReply(@Param("id") UUID id, @Param("noticeId") UUID noticeId, @Param("memberId") UUID memberId,
			@Param("body") String body, @Param("now") Instant now);

	Optional<ReplyAuthor> findReplyAuthor(@Param("roomId") UUID roomId,
			@Param("noticeId") UUID noticeId, @Param("id") UUID id);

	void hideNoticeReply(@Param("id") UUID id, @Param("now") Instant now);

	Optional<SocketSeat> findSocketSeat(@Param("roomId") UUID roomId,
			@Param("userId") UUID userId, @Param("participationId") UUID participationId);

	record SocketSeat(UUID memberId, boolean cameraAllowed) {
	}

	List<EntryRef> findEntriesOlderThan(@Param("cutoff") Instant cutoff);

	Optional<String> findLastLeaveReason(@Param("roomId") UUID roomId, @Param("userId") UUID userId);

	record EntryRef(UUID id, UUID roomId, UUID userId) {
	}

	void deleteActivitiesBefore(@Param("cutoff") Instant cutoff);

	Optional<ActivityKey> activityKey(@Param("roomId") UUID roomId, @Param("id") UUID id);

	List<RoomActivityPage.Item> listActivities(@Param("roomId") UUID roomId,
			@Param("before") ActivityKey before, @Param("limit") int limit);

	Optional<RoomRow> findRoom(UUID roomId);

	Optional<RoomRow> lockRoom(UUID roomId);

	Optional<RoomEntry.Member> findMember(@Param("roomId") UUID roomId, @Param("userId") UUID userId);

	Optional<ActiveParticipation> findActiveParticipation(UUID userId);

	int countMembers(UUID roomId);

	List<UUID> findActiveRoomIds(UUID userId);

	Optional<WithdrawalSuccessor> pickWithdrawalSuccessor(UUID roomId);

	void deleteUserParticipations(UUID userId);

	void deleteUserMemberships(UUID userId);

	record WithdrawalSuccessor(UUID id, UUID userId) {
	}

	void insertMember(NewMember member);

	void updateMemberSeat(@Param("id") UUID id, @Param("nickname") String nickname,
			@Param("statusMessage") String statusMessage, @Param("displayMode") RoomSeatChoice.Mode displayMode,
			@Param("petLook") RoomSeatChoice.PetLook petLook, @Param("now") Instant now);

	void touchMember(@Param("id") UUID id, @Param("now") Instant now);

	void insertParticipation(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("userId") UUID userId,
			@Param("memberId") UUID memberId, @Param("consentedAt") Instant consentedAt, @Param("now") Instant now);

	Optional<UUID> findTargetUser(@Param("roomId") UUID roomId, @Param("memberId") UUID memberId);

	Optional<UUID> lockTargetUser(@Param("roomId") UUID roomId, @Param("memberId") UUID memberId);

	List<UUID> findInactiveHostRooms(@Param("cutoff") Instant cutoff);

	boolean isHostInactive(@Param("roomId") UUID roomId, @Param("cutoff") Instant cutoff);

	List<UUID> findRecentHostCandidates(@Param("roomId") UUID roomId, @Param("cutoff") Instant cutoff);

	Optional<UUID> findRecentMember(@Param("roomId") UUID roomId, @Param("userId") UUID userId,
			@Param("cutoff") Instant cutoff);

	void updateHost(@Param("roomId") UUID roomId, @Param("hostId") UUID hostId, @Param("now") Instant now);

	void insertHostChanged(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("userId") UUID userId,
			@Param("memberId") UUID memberId, @Param("reason") String reason, @Param("now") Instant now);

	int endParticipation(@Param("id") UUID id, @Param("reason") String reason, @Param("now") Instant now);

	void endMember(@Param("id") UUID id, @Param("reason") String reason, @Param("now") Instant now);

	void closeRoom(@Param("roomId") UUID roomId, @Param("now") Instant now);

	void updateSettings(SettingsUpdate settings);

	record SettingsUpdate(UUID roomId, String name, RoomCategory category, int goalMinutes, int capacity,
			String description, String nicknameRule, String passwordHash, Instant now) {
	}

	void updateParticipationConsent(@Param("id") UUID id, @Param("consentedAt") Instant consentedAt);

	record RoomRow(UUID id, UUID hostId, int capacity, String passwordHash, String nicknameRule, String status,
			int version) {
	}

	record ActiveParticipation(UUID id, UUID roomId, Instant videoConsentedAt) {
	}

	record NewMember(UUID id, UUID roomId, UUID userId, String nickname, String statusMessage,
			RoomSeatChoice.Mode displayMode, RoomSeatChoice.PetLook petLook, Instant now) {
	}

	record Creation(UUID id, UUID hostId, UUID requestKey, String name, RoomCategory category, int goalMinutes,
			int capacity, String passwordHash, String description, String nicknameRule, Instant now) {
	}

	record ActivityKey(UUID id, Instant occurredAt) {
	}

	record ReplyAuthor(UUID id, UUID authorUserId) {
	}

	record NoticeRow(UUID id, String author, String text, boolean pinned, Instant createdAt, int version) {
	}
}
