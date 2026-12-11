# FocusSessionServiceImpl.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/FocusSessionServiceImpl.java)

## 역할과 변경 내용

내 활성 세션의 기기 UUID가 다르면 충돌로 처리하고, 내 자동 종료 결과가 없으면 찾을 수 없음으로 응답한다.

## 핵심 코드

```java
// 수정 또는 추가
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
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
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;

// ... 기존 구현 생략

@Service
@RequiredArgsConstructor
public class FocusSessionServiceImpl implements FocusSessionService {
	private static final long MAX_FUTURE_START_SECONDS = 60;

	private final UserDao userDao;
	private final FocusSessionDao focusSessionDao;
	private final SessionEventDao sessionEventDao;
	private final AppTime appTime;

	@Transactional(readOnly = true)
	@Override
	public Optional<FocusSession> active(UUID userId, UUID clientDeviceId) {
		Optional<FocusSession> active = focusSessionDao.findActive(userId);
		if (active.isPresent() && !active.get().getClientDeviceId().equals(clientDeviceId.toString())) {
			throw new BusinessException(ErrorCode.SESSION_ON_OTHER_DEVICE);
		}
		return active;
	}

	@Transactional(readOnly = true)
	@Override
	public FocusSession autoEnded(UUID userId, UUID sessionId) {
		return focusSessionDao.findAutoEnded(userId, sessionId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
	}
```
