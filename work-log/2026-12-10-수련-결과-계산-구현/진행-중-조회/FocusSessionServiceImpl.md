# FocusSessionServiceImpl.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/FocusSessionServiceImpl.java)

인증 사용자와 시작 기기를 확인한 뒤 동일한 조회 트랜잭션에서 순공을 계산한다.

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

// ... 기존 구현 생략

@Service
@RequiredArgsConstructor
public class FocusSessionServiceImpl implements FocusSessionService {
	private static final long MAX_FUTURE_START_SECONDS = 60;

	private final UserDao userDao;
	private final FocusSessionDao focusSessionDao;
	private final SessionEventDao sessionEventDao;
	private final AppTime appTime;
	private final SessionResultService sessionResultService;

	@Transactional(readOnly = true)
	@Override
	public Optional<ActiveResult> active(UUID userId, UUID clientDeviceId) {
		Optional<FocusSession> active = focusSessionDao.findActive(userId);
		if (active.isPresent() && !active.get().getClientDeviceId().equals(clientDeviceId.toString())) {
			throw new BusinessException(ErrorCode.SESSION_ON_OTHER_DEVICE);
		}
		return active.map(session -> new ActiveResult(session, sessionResultService.currentFocusSeconds(session)));
	}
```
