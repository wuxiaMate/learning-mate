# SessionEndService.java

잠금을 얻은 뒤 만료를 다시 판단하고, 사유별 종료 시각과 보상을 기존 출관 처리로 저장한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/SessionEndService.java)

```java
package com.wuxiamate.focus.service;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.wuxiamate.focus.calculator.SessionTimeCalculator;
import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.dao.SessionEventDao;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.focus.dto.request.EndFocusSessionRequest;
import com.wuxiamate.focus.dto.response.EndFocusSessionResponse;
import com.wuxiamate.focus.enums.EventReason;
import com.wuxiamate.focus.enums.EventSource;
import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;
public class SessionEndService {

// ... 기존 구현 생략

// 추가 또는 수정
	@Transactional
	public void endExpired(UUID userId, UUID sessionId, Instant cutoff) {
		FocusSession session = findOwnedForUpdate(userId, sessionId);
		if (session.getStatus() != SessionStatus.ACTIVE) {
			return;
		}
		Instant lastSeen = session.getLastSeenAt();
		Instant pauseStarted = session.getStateChangedAt();
		boolean pauseExpired = session.getCurrentState() == SessionState.PAUSED && pauseStarted.isBefore(cutoff);
		boolean connectionExpired = lastSeen.isBefore(cutoff);
		if (!pauseExpired && !connectionExpired) {
			return;
		}

		// 둘 다 넘겼으면 먼저 만료된 기준을 사용한다. 동률은 일시정지 종료로 기록한다.
		boolean endForPause = pauseExpired && (!connectionExpired || !pauseStarted.isAfter(lastSeen));
		Instant endedAt = endForPause ? pauseStarted : lastSeen;
		// 클라이언트의 시작 시각이 서버의 첫 수신보다 늦으면 시작점에서 폐기한다.
		if (endedAt.isBefore(session.getStartedAt())) {
			endedAt = session.getStartedAt();
		}
		int seq = sessionEventDao.findLatest(sessionId).orElseThrow().getSeq();
		saveEnd(session, endedAt, seq + 1, EventSource.SYSTEM, endForPause ? "PAUSE_TIMEOUT" : "CONNECTION_LOST");
		sessionRewardService.settle(userId, sessionId);
	}

// ... 기존 구현 생략

// 추가 또는 수정
	private void saveEnd(FocusSession session, Instant endedAt, int seq, EventSource source, String endReason) {
		UUID sessionId = session.getId();
		Instant now = appTime.now();
		sessionEventDao.insert(SessionEvent.record(sessionId, UUID.randomUUID(), seq, EventType.END,
				source, null, endedAt, now));

		// 초로 내린 구간 경계가 실제 1초 미만 수련을 1초로 만들지 않게 한다.
		SessionStatus status = endedAt.isBefore(session.getStartedAt().plusSeconds(1))
				? SessionStatus.DISCARDED : SessionStatus.ENDED;
		if (status == SessionStatus.ENDED) {
			sessionResultService.saveResult(sessionId, endedAt);
		}
		focusSessionDao.markEnded(sessionId, status, endedAt, endReason, appTime.now());
	}
```
