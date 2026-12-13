# QuestService.java · FC-QT-100-002

[원본](../../../backend/src/main/java/com/wuxiamate/quest/service/QuestService.java) · [작업 기록](../README.md)

추첨 결과와 진행량·수령 이력을 합쳐 상태와 기간을 반환한다. 로그인 회원의 일일 퀘스트 4개와 수령 상태 조회에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 추첨 결과와 진행량·수령 이력을 합쳐 상태와 기간을 반환한다
package com.wuxiamate.quest.service;

import java.time.Instant;
import java.time.LocalDate;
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
		return new QuestBoard(now, page(user, QuestPeriod.DAILY, now, metrics));
	}

	private Page page(User user, QuestPeriod period, Instant now, Map<QuestMetric, Integer> metrics) {
		LocalDate start = time.dateAt(now);
		LocalDate end = start.plusDays(1);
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
				items.size(), 1, items);
	}
}
```
