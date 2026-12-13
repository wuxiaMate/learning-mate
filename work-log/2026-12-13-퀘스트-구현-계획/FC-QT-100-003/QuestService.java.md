# QuestService.java · FC-QT-100-003

[원본](../../../backend/src/main/java/com/wuxiamate/quest/service/QuestService.java) · [작업 기록](../README.md)

같은 시각·지표로 두 기간의 과제와 남은 일수를 계산한다. 첫 주 가입일을 반영한 주간 15개 조회와 상태 배치에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.service;

import java.time.Instant;
import java.time.LocalDate;
// 수정 · 같은 시각·지표로 두 기간의 과제와 남은 일수를 계산한다
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.quest.dao.QuestDao;
import com.wuxiamate.quest.dto.response.QuestBoard;
import com.wuxiamate.quest.dto.response.QuestBoard.*;
import com.wuxiamate.quest.enums.QuestMetric;
import com.wuxiamate.quest.enums.QuestPeriod;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class QuestService {
	private final QuestDao dao;
	private final UserDao users;
	private final AppTime time;
	private final QuestCatalog catalog;
	private final QuestProgress progress;

	@Transactional(readOnly = true)
	public QuestBoard board(UUID userId) {
		User user = users.findById(userId).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		Instant now = time.now();
		var metrics = progress.calculate(userId, now);
		return new QuestBoard(now, page(user, QuestPeriod.DAILY, now, metrics),
				page(user, QuestPeriod.WEEKLY, now, metrics));
	}

	private Page page(User user, QuestPeriod period, Instant now, Map<QuestMetric, Integer> metrics) {
		boolean daily = period == QuestPeriod.DAILY;
		LocalDate start = daily ? time.dateAt(now) : time.weekStartAt(now);
		LocalDate end = start.plusDays(daily ? 1 : 7);
		var draw = catalog.draw(user.getId(), period, start, time.dateAt(user.getCreatedAt()));
		var claimed = dao.claimed(user.getId(), period, start);
		var items = draw.quests().stream().map(quest -> {
			int value = metrics.get(quest.metric());
			var status = claimed.contains(quest.id()) ? Status.CLAIMED
					: quest.completed(value) ? Status.CLAIMABLE : Status.IN_PROGRESS;
			int current = status == Status.CLAIMED ? quest.goal() : Math.min(quest.goal(), value);
			return new Item(quest.id(), quest.title(), quest.metric().unit(), current, quest.goal(), quest.reward(), status);
		}).toList();
		return new Page(period, start, time.dayRange(end).from(), draw.version(), draw.candidateCount(),
				items.size(), (int) ChronoUnit.DAYS.between(time.dateAt(now), end), items);
	}
}
```
