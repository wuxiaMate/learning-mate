# FocusSessionServiceImpl.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/FocusSessionServiceImpl.java)

입관 이벤트를 저장한 뒤 같은 트랜잭션에서 상태 변경을 알린다. 기존 요청 재시도에는 중복 알림을 보내지 않는다.

## 주요 구현

```java
package com.wuxiamate.focus.service;
// 기존 구현 생략
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
// 수정
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.dao.SessionEventDao;
import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ConstraintViolations;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.plan.dao.PlanDao;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;
// 기존 구현 생략
import lombok.RequiredArgsConstructor;
// 기존 구현 생략
@Service
@RequiredArgsConstructor
public class FocusSessionServiceImpl implements FocusSessionService {
// 기존 구현 생략
	private final FocusSessionDao focusSessionDao;
	private final SessionEventDao sessionEventDao;
	private final PlanDao planDao;
	private final AppTime appTime;
// 수정
	private final ApplicationEventPublisher focusEvents;
	private final SessionResultService sessionResultService;

	@Transactional(readOnly = true)
	@Override
// 기존 구현 생략
	public StartResult start(UUID userId, StartFocusSessionRequest request) {
		// 같은 사용자의 동시 요청이 회차를 배정하고 세션을 만드는 구간을 직렬화한다.
		User user = userDao.findByIdForUpdate(userId).orElse(null);
// 기존 구현 생략
			}
			throw ex;
		}
		sessionEventDao.insert(SessionEvent.start(session));
// 수정
		focusEvents.publishEvent(new FocusStateChanged(userId));
		return new StartResult(session, true);
	}
}
```
