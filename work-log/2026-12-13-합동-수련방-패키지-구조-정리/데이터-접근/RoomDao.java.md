# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dao/RoomDao.java) · [전체 변경 기록](../README.md)

MyBatis의 수련방 조회·저장 인터페이스다. 서비스가 소유하던 활동 커서와 공지 행·답변 작성자 조회 타입을 DAO로 옮겨 서비스 의존을 없앴다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomDao.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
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
	// ... 기존 구현 생략
	Optional<RoomInvite> findInvite(@Param("roomId") UUID roomId, @Param("now") Instant now);
	List<NoticeRow> listNotices(UUID roomId);
	List<RoomNoticeBoard.Reply> listNoticeReplies(@Param("roomId") UUID roomId, @Param("viewerId") UUID viewerId);
	Optional<ReplyAuthor> findReplyAuthor(@Param("roomId") UUID roomId,
			@Param("noticeId") UUID noticeId, @Param("id") UUID id);
	Optional<ActivityKey> activityKey(@Param("roomId") UUID roomId, @Param("id") UUID id);

	List<RoomActivityPage.Item> listActivities(@Param("roomId") UUID roomId,
			@Param("before") ActivityKey before, @Param("limit") int limit);

	// ... 기존 구현 생략
	record ActivityKey(UUID id, Instant occurredAt) {
	}

	record ReplyAuthor(UUID id, UUID authorUserId) {
	}

	record NoticeRow(UUID id, String author, String text, boolean pinned, Instant createdAt, int version) {
	}
	// ... 기존 구현 생략
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 수련방·멤버십·참여 이력과 공지의 저장 및 잠금 */
@Mapper
public interface RoomDao {
	// ------------------------------------------------------------
	// 1. 공개 목록과 초대
	// ------------------------------------------------------------

	/** 1. 검색어와 분류 등 조회 조건에 맞는 공개 방 요약 목록 반환 */
	List<RoomSummary> list(@Param("viewerId") UUID viewerId, @Param("category") RoomCategory category,
			@Param("query") String query);
// … 기존 구현 생략
```
