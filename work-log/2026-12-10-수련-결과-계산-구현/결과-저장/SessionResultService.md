# SessionResultService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/SessionResultService.java)

활성 수련의 순공을 읽기 전용으로 계산한다. 출관 트랜잭션에서 구간을 재생성하고 결과 합계와 계산 버전을 함께 기록할 수 있도록 한다.

```java
// 수정 또는 추가
package com.wuxiamate.focus.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.calculator.SessionTimeCalculator;
import com.wuxiamate.focus.calculator.SessionTimeCalculator.Result;
import com.wuxiamate.focus.dao.FocusSegmentDao;
import com.wuxiamate.focus.dao.FocusSegmentDao.Row;
import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.dao.SessionEventDao;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.global.time.AppTime;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SessionResultService {
	private static final int INSERT_BATCH_SIZE = 250;
	private final FocusSegmentDao focusSegmentDao;
	private final FocusSessionDao focusSessionDao;
	private final SessionEventDao sessionEventDao;
	private final AppTime appTime;

	public int currentFocusSeconds(FocusSession session) {
		List<SessionEvent> events = sessionEventDao.findAllBySessionIdOrderBySeqAsc(session.getId());
		Instant through = appTime.now();
		if (SessionTimeCalculator.hasConnectionGap(session.getLastSeenAt(), through)) {
			// 이벤트 전송에서 서버 일시정지를 기록하는 경계와 맞춘다.
			through = session.getLastSeenAt();
			if (!events.isEmpty() && events.getLast().getOccurredAt().isAfter(through)) {
				through = events.getLast().getOccurredAt();
			}
		}
		return SessionTimeCalculator.calculate(events, through).focusSeconds();
	}

	/** 호출자는 세션 행을 잠근 종료 또는 재계산 트랜잭션에서 이 메서드를 실행한다. */
	@Transactional(propagation = Propagation.MANDATORY)
	public Result saveResult(UUID sessionId, Instant endedAt) {
		var events = sessionEventDao.findAllBySessionIdOrderBySeqAsc(sessionId);
		Result result = SessionTimeCalculator.calculate(events, endedAt);
		focusSegmentDao.deleteBySessionId(sessionId);

		List<Row> rows = new ArrayList<>();
		int seq = 1;
		for (var segment : result.segments()) {
			rows.add(new Row(UuidV7.next(), seq++, segment));
			if (rows.size() == INSERT_BATCH_SIZE) {
				focusSegmentDao.insertAll(sessionId, rows);
				rows.clear();
			}
		}
		if (!rows.isEmpty()) {
			focusSegmentDao.insertAll(sessionId, rows);
		}
		focusSessionDao.updateCalculation(sessionId, result, SessionTimeCalculator.VERSION, appTime.now());
		return result;
	}
}
```
