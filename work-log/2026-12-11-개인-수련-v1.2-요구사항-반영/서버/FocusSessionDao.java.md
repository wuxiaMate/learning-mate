# FocusSessionDao.java

출관에서 이동한 계획 수를 세션 결과 갱신에 전달한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dao/FocusSessionDao.java)

```java
package com.wuxiamate.focus.dao;
public interface FocusSessionDao {

// ... 기존 구현 생략

// 추가 또는 수정
	void updateEventState(@Param("sessionId") UUID sessionId, @Param("state") SessionState state,
			@Param("stateChangedAt") Instant stateChangedAt, @Param("lastSeenAt") Instant lastSeenAt);

	void markEnded(@Param("sessionId") UUID sessionId, @Param("status") SessionStatus status,
			@Param("endedAt") Instant endedAt, @Param("endReason") String endReason,
			@Param("pushedPlanCount") int pushedPlanCount, @Param("updatedAt") Instant updatedAt);

	void updateCalculation(@Param("sessionId") UUID sessionId, @Param("result") Result result,
			@Param("calcVersion") int calcVersion, @Param("calculatedAt") Instant calculatedAt);
```
