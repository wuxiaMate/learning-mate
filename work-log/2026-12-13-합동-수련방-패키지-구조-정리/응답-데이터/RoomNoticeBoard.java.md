# RoomNoticeBoard.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/response/RoomNoticeBoard.java) · [전체 변경 기록](../README.md)

방 안내와 공지·답변을 하나의 응답으로 반환한다. 응답에 종속된 Notice와 Reply를 함께 옮겼다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomNoticeService.java 내부 Board`이다.

```java
// 추가 — 중첩 타입을 분리
package com.wuxiamate.room.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RoomNoticeBoard(RoomSummary room, String nicknameRule, String hostNickname, boolean owned, UUID myMemberId,
		List<Notice> notices) {
	public record Notice(UUID id, String author, String text, boolean pinned, Instant createdAt, int version,
			List<Reply> replies) {
	}

	public record Reply(UUID id, UUID noticeId, boolean mine, String author, String text, Instant createdAt) {
	}
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 공지 목록과 작성·관리 권한 */
public record RoomNoticeBoard(RoomSummary room, String nicknameRule, String hostNickname, boolean owned, UUID myMemberId,
		List<Notice> notices) {
	/** 공지 본문과 고정 상태 및 답글 */
	public record Notice(UUID id, String author, String text, boolean pinned, Instant createdAt, int version,
			List<Reply> replies) {
// … 기존 구현 생략
```
