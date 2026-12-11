# FocusSessionServiceImpl.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/FocusSessionServiceImpl.java)

## 역할과 변경 내용

기존 멱등 처리를 거친 신규 세션의 생성자에 기기 종류와 앱 버전을 전달한다.

## 핵심 코드

```java
// 수정 또는 추가
import java.time.Instant;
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

// ... 기존 구현 생략

@Service
@RequiredArgsConstructor
public class FocusSessionServiceImpl implements FocusSessionService {

// ... 기존 구현 생략

	@Transactional
	@Override
	public StartResult start(UUID userId, StartFocusSessionRequest request) {
		// 같은 사용자의 동시 요청이 회차를 배정하고 세션을 만드는 구간을 직렬화한다.
		User user = userDao.findByIdForUpdate(userId).orElse(null);
		if (user == null || user.getStatus() != User.Status.ACTIVE) {
			throw new BusinessException(ErrorCode.UNAUTHENTICATED);
		}

		FocusSession existing = focusSessionDao.findByUserIdAndClientKey(userId, request.clientKey())
				.orElse(null);
		if (existing != null) {
			if (!existing.getClientDeviceId().equals(request.clientDeviceId().toString())) {
				throw new BusinessException(ErrorCode.SESSION_ALREADY_ACTIVE);
			}
			return new StartResult(existing, false);
		}
		if (focusSessionDao.existsByUserIdAndStatus(userId, SessionStatus.ACTIVE)) {
			throw new BusinessException(ErrorCode.SESSION_ALREADY_ACTIVE);
		}

		Instant now = appTime.now();
		Instant startedAt = request.startedAt().toInstant();
		boolean seclusion = request.kind() == SessionKind.SECLUSION;
		if (startedAt.isAfter(now.plusSeconds(MAX_FUTURE_START_SECONDS))
				|| seclusion != (request.targetSeconds() != null)
				|| !request.placeCode().supports(request.kind())) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}

		int roundNo = focusSessionDao.findLatestRoundNo(userId) + 1;
		FocusSession session = FocusSession.start(
				user, roundNo, request.clientKey(), request.kind(), request.title(), request.targetSeconds(),
				request.placeCode(), request.clientDeviceId(), request.clientPlatform(), request.clientAppVersion(),
				startedAt, now);
		try {
			focusSessionDao.insert(session);
		} catch (DuplicateKeyException ex) {
			if ("uk_focus_sessions_one_active".equals(ConstraintViolations.nameOf(ex))) {
				throw new BusinessException(ErrorCode.SESSION_ALREADY_ACTIVE);
			}
			throw ex;
		}
		sessionEventDao.insert(SessionEvent.start(session));
		return new StartResult(session, true);
	}
}
```
