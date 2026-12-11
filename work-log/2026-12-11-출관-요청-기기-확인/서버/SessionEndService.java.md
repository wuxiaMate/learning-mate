# SessionEndService.java

세션 소유권과 기기를 확인한다. 다른 기기 출관은 서버가 종료 시각을 정하며 두 경로 모두 같은 트랜잭션에서 결과를 확정한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/SessionEndService.java)

```java
package com.wuxiamate.focus.service;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.stereotype.Service;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import lombok.RequiredArgsConstructor;
public class SessionEndService {

// ... 기존 구현 생략
// 수정
	@Transactional
	public FocusSession end(UUID userId, UUID sessionId, EndFocusSessionRequest request) {
		FocusSession session = findOwnedForUpdate(userId, sessionId);
		if (!session.getClientDeviceId().equals(request.clientDeviceId().toString())) {
			throw new BusinessException(ErrorCode.SESSION_ON_OTHER_DEVICE);
		}
		return finish(session, request.endedAt().toInstant());
	}

	@Transactional
	public FocusSession endFromOtherDevice(UUID userId, UUID sessionId, UUID clientDeviceId) {
		FocusSession session = findOwnedForUpdate(userId, sessionId);
		if (session.getClientDeviceId().equals(clientDeviceId.toString())) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		return finish(session, null);
	}

	private FocusSession findOwnedForUpdate(UUID userId, UUID sessionId) {
		return focusSessionDao.findOwnedForUpdate(userId, sessionId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
	}

	private FocusSession finish(FocusSession session, Instant clientEndedAt) {
		if (session.getStatus() != SessionStatus.ACTIVE) {
			return session;
		}

		UUID sessionId = session.getId();
		Instant now = appTime.now();
		SessionEvent latest = sessionEventDao.findLatest(sessionId).orElseThrow();
		// 다른 기기 출관은 서버 시각과 마지막 저장 이벤트 중 늦은 시각을 사용한다.
		Instant serverEndedAt = latest.getOccurredAt().isAfter(now) ? latest.getOccurredAt() : now;
		Instant requestedAt = clientEndedAt == null ? serverEndedAt : clientEndedAt;
		Instant endedAt = requestedAt.truncatedTo(ChronoUnit.MICROS);
		if (endedAt.isBefore(latest.getOccurredAt()) || requestedAt.isAfter(now.plusSeconds(MAX_FUTURE_SECONDS))) {
			throw new BusinessException(ErrorCode.INVALID_EVENT_TIME);
		}
// ... 기존 구현 생략
```
