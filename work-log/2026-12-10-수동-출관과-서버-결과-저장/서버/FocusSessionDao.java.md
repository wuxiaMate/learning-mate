# FocusSessionDao.java

세션 상태와 종료 시각·사유를 저장하는 매퍼 메서드를 추가해요. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dao/FocusSessionDao.java)

```java
// 추가 또는 수정
package com.wuxiamate.focus.dao;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.calculator.SessionTimeCalculator.Result;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;

@Mapper
public interface FocusSessionDao {

	Optional<FocusSession> findOwnedForUpdate(@Param("userId") UUID userId, @Param("sessionId") UUID sessionId);

	void updateEventState(@Param("sessionId") UUID sessionId, @Param("state") SessionState state,
			@Param("stateChangedAt") Instant stateChangedAt, @Param("lastSeenAt") Instant lastSeenAt);

	void markEnded(@Param("sessionId") UUID sessionId, @Param("status") SessionStatus status,
			@Param("endedAt") Instant endedAt, @Param("endReason") String endReason, @Param("updatedAt") Instant updatedAt);

	void updateCalculation(@Param("sessionId") UUID sessionId, @Param("result") Result result,
			@Param("calcVersion") int calcVersion, @Param("calculatedAt") Instant calculatedAt);

	Optional<FocusSession> findById(@Param("sessionId") UUID sessionId);

	Optional<FocusSession> findByUserIdAndClientKey(@Param("userId") UUID userId, @Param("clientKey") UUID clientKey);

	Optional<FocusSession> findActive(@Param("userId") UUID userId);

	Optional<FocusSession> findAutoEnded(@Param("userId") UUID userId, @Param("sessionId") UUID sessionId);

	boolean existsByUserIdAndStatus(@Param("userId") UUID userId, @Param("status") SessionStatus status);

	int findLatestRoundNo(@Param("userId") UUID userId);

	int insert(FocusSession session);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
```
