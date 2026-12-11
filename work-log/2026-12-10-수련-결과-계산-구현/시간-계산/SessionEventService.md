# SessionEventService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/SessionEventService.java)

연결 공백 판정의 120초 경계를 이벤트 기록과 시간 계산기가 함께 사용한다.

```java
// 수정 또는 추가
import com.wuxiamate.focus.calculator.SessionTimeCalculator;
import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.dao.SessionEventDao;

// ... 기존 구현 생략

@Service
@RequiredArgsConstructor
public class SessionEventService {
	private static final long MAX_FUTURE_SECONDS = 60;
	private static final Set<EventReason> UNKNOWN_REASONS =
			Set.of(EventReason.LOW_LIGHT, EventReason.OCCLUDED, EventReason.CAMERA_LOST, EventReason.OTHER);

// ... 기존 구현 생략

	@Transactional
	public Result record(UUID userId, UUID sessionId, SessionEventsRequest request) {
		// 같은 세션의 이벤트 순번 배정과 상태 갱신을 직렬화한다.
		FocusSession session = focusSessionDao.findOwnedForUpdate(userId, sessionId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
		if (!session.getClientDeviceId().equals(request.clientDeviceId().toString())) {
			throw new BusinessException(ErrorCode.SESSION_ON_OTHER_DEVICE);
		}

		List<Event> pending = distinctNewEvents(sessionId, request.events());
		if (session.getStatus() != SessionStatus.ACTIVE) {
			if (!request.events().isEmpty() && pending.isEmpty()) {
				return new Result(session.getCurrentState(), session.getLastSeenAt());
			}
			throw new BusinessException(ErrorCode.SESSION_ALREADY_ENDED);
		}

		Instant now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		Instant previous = session.getLastSeenAt();
		Instant receivedAt = now.isAfter(previous) ? now : previous;
		SessionEvent latest = sessionEventDao.findLatest(sessionId).orElseThrow();
		Instant gapStart = latest.getOccurredAt().isAfter(previous) ? latest.getOccurredAt() : previous;
		boolean gapPending = SessionTimeCalculator.hasConnectionGap(previous, receivedAt);
		int seq = latest.getSeq();
		Instant lastOccurred = latest.getOccurredAt();
		SessionState state = session.getCurrentState();
		Instant stateChangedAt = session.getStateChangedAt();
```
