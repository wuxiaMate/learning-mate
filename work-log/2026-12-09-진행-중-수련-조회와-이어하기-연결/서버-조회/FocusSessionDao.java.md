# FocusSessionDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dao/FocusSessionDao.java)

## 역할과 변경 내용

MyBatis에 사용자별 활성 세션과 사용자·세션 UUID로 자동 종료 결과를 읽는 메서드를 추가한다.

## 핵심 코드

```java
// 수정 또는 추가
package com.wuxiamate.focus.dao;

import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionStatus;

@Mapper
public interface FocusSessionDao {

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
