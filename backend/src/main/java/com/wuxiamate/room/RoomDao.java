package com.wuxiamate.room;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RoomDao {
	List<RoomSummary> list(@Param("viewerId") UUID viewerId, @Param("category") RoomCategory category);
	Optional<RoomSummary> findCreated(@Param("viewerId") UUID viewerId, @Param("requestKey") UUID requestKey);

	void insertRoom(Creation room);

	void insertHostMember(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("userId") UUID userId,
			@Param("nickname") String nickname, @Param("now") Instant now);

	void insertFirstNotice(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("memberId") UUID memberId,
			@Param("body") String body, @Param("now") Instant now);

	void insertActivity(@Param("id") UUID id, @Param("roomId") UUID roomId, @Param("userId") UUID userId,
			@Param("type") String type, @Param("now") Instant now);

	record Creation(UUID id, UUID hostId, UUID requestKey, String name, RoomCategory category, int goalMinutes,
			int capacity, String passwordHash, String description, String nicknameRule, Instant now) {
	}
}
