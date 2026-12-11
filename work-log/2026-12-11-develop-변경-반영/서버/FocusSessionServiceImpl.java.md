# FocusSessionServiceImpl.java

계획 소유권 검사 뒤 계획 ID와 기기 정보를 수련 생성에 전달한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/FocusSessionServiceImpl.java)

```java
// 수정
package com.wuxiamate.focus.service;
// … 기존 구현 생략

// 수정
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
// … 기존 구현 생략

// 수정
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
// … 기존 구현 생략

// 수정
public class FocusSessionServiceImpl implements FocusSessionService {
// … 기존 구현 생략

// 수정
		UUID planId = request.planId();
		if (planId != null && planDao.findVisible(userId, planId).isEmpty()) {
			throw new BusinessException(ErrorCode.PLAN_NOT_FOUND);
		}

		int roundNo = focusSessionDao.findLatestRoundNo(userId) + 1;
		FocusSession session = FocusSession.start(
				user, roundNo, request.clientKey(), request.kind(), request.title(), request.targetSeconds(),
				request.placeCode(), request.clientDeviceId(), request.clientPlatform(), request.clientAppVersion(),
// … 기존 구현 생략
```
