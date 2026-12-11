# FocusSessionDao.java

만료 후보의 수련·사용자 UUID를 페이지 단위로 읽는 계약을 정의한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dao/FocusSessionDao.java)

```java
package com.wuxiamate.focus.dao;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.wuxiamate.focus.calculator.SessionTimeCalculator.Result;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;

// ... 기존 구현 생략

// 추가 또는 수정
@Mapper
public interface FocusSessionDao {

	record AutoEndCandidate(UUID id, UUID userId) {
	}

	List<AutoEndCandidate> findAutoEndCandidates(@Param("cutoff") Instant cutoff,
			@Param("afterId") UUID afterId, @Param("limit") int limit);
```
