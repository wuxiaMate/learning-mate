# SessionRewardService.java

이전 자동 종료 수련의 보상이 없는 경우에도 복구 결과를 조회할 수 있도록 선택 조회를 제공한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/growth/service/SessionRewardService.java)

```java
package com.wuxiamate.growth.service;
public class SessionRewardService {

// ... 기존 구현 생략

// 추가 또는 수정

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// ... 기존 구현 생략

// 추가 또는 수정
	// ------------------------------------------------------------

	/** 1. 사용자 소유의 저장된 보상 반환. 타인 수련이나 미정산이면 404 SESSION_REWARD_NOT_FOUND */
	public SessionRewardResponse get(UUID userId, UUID sessionId) {
		return find(userId, sessionId).orElseThrow(() -> new BusinessException(ErrorCode.SESSION_REWARD_NOT_FOUND));
	}

	public Optional<SessionRewardResponse> find(UUID userId, UUID sessionId) {
		return rewardDao.find(userId, sessionId).map(SessionRewardResponse::from);
	}
}
```
