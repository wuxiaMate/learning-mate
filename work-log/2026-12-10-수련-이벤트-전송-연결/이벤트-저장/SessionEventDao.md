# SessionEventDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dao/SessionEventDao.java)

마지막 순번과 요청에 포함된 기존 이벤트 UUID를 필요한 범위에서 조회한다.

```java
// 수정
package com.wuxiamate.focus.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.dto.SessionEvent;

@Mapper
public interface SessionEventDao {

	List<SessionEvent> findAllBySessionIdOrderBySeqAsc(@Param("sessionId") UUID sessionId);

	Optional<SessionEvent> findLatest(@Param("sessionId") UUID sessionId);

	List<UUID> findExistingIds(@Param("sessionId") UUID sessionId, @Param("eventIds") List<UUID> eventIds);

	int insert(SessionEvent event);
}
```
