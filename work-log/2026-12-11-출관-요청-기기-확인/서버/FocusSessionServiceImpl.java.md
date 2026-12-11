# FocusSessionServiceImpl.java

다른 기기에서 활성 세션을 조회하면 같은 계정의 종료 대상 UUID를 오류 상세로 전달한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/FocusSessionServiceImpl.java)

```java
package com.wuxiamate.focus.service;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.plan.dao.PlanDao;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;
import lombok.RequiredArgsConstructor;
public class FocusSessionServiceImpl implements FocusSessionService {

// ... 기존 구현 생략
// 수정
	@Transactional(readOnly = true)
	@Override
	public Optional<ActiveResult> active(UUID userId, UUID clientDeviceId) {
		Optional<FocusSession> active = focusSessionDao.findActive(userId);
		if (active.isPresent() && !active.get().getClientDeviceId().equals(clientDeviceId.toString())) {
			throw new BusinessException(ErrorCode.SESSION_ON_OTHER_DEVICE,
					Map.of("sessionId", active.get().getId()));
		}
		return active.map(session -> new ActiveResult(session, sessionResultService.currentFocusSeconds(session)));
	}
// ... 기존 구현 생략
```
