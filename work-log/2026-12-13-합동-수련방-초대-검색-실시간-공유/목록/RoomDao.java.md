# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

검색·초대와 진행 중인 세션, 세션 이벤트, 최신 공지에 필요한 MyBatis 조회 계약을 추가했다.

## 주요 구현

```java
package com.wuxiamate.room;
// 기존 구현 생략
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// 수정
import com.wuxiamate.focus.dto.SessionEvent;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RoomDao {
// 수정
	List<RoomSummary> list(@Param("viewerId") UUID viewerId, @Param("category") RoomCategory category,
			@Param("query") String query);

	void saveInvite(@Param("roomId") UUID roomId, @Param("code") String code, @Param("expiresAt") Instant expiresAt);

	Optional<RoomInviteService.Invite> findInvite(@Param("roomId") UUID roomId, @Param("now") Instant now);

	Optional<RoomSummary> resolveInvite(@Param("viewerId") UUID viewerId, @Param("code") String code,
			@Param("now") Instant now);

	Optional<RoomSummary> findCreated(@Param("viewerId") UUID viewerId, @Param("requestKey") UUID requestKey);

	void insertRoom(Creation room);

// 기존 구현 생략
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

	List<RoomNoticeService.NoticeRow> listNotices(UUID roomId);
// 기존 구현 생략
}
```
