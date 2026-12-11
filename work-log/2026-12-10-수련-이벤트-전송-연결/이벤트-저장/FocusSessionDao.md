# FocusSessionDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dao/FocusSessionDao.java)

세션 소유권을 확인하며 행을 잠그고, 수신 뒤 수련 상태와 마지막 수신 시각을 갱신한다.

```java
// 수정
package com.wuxiamate.focus.dao;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;

@Mapper
public interface FocusSessionDao {

	Optional<FocusSession> findOwnedForUpdate(@Param("userId") UUID userId, @Param("sessionId") UUID sessionId);

	void updateEventState(@Param("sessionId") UUID sessionId, @Param("state") SessionState state,
			@Param("stateChangedAt") Instant stateChangedAt, @Param("lastSeenAt") Instant lastSeenAt);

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
