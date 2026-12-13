# QuestService.java · 선언부-주석

[원본](../../../backend/src/main/java/com/wuxiamate/quest/service/QuestService.java) · [작업 기록](../README.md)

퀘스트 목록 조회와 사용자별 중복 지급 방지 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.service;
// … 기존 구현 생략
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
// … 기존 구현 생략
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
// 수정 · 퀘스트 목록 조회와 사용자별 중복 지급 방지 역할을 선언에 명시했다
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.service.GrowthService;
import com.wuxiamate.quest.dao.QuestDao;
import com.wuxiamate.quest.dto.request.ClaimRequest;
import com.wuxiamate.quest.dto.response.ClaimResult;
import com.wuxiamate.quest.dto.response.QuestBoard.*;
import com.wuxiamate.quest.dto.response.QuestBoard;
import com.wuxiamate.quest.enums.QuestMetric;
import com.wuxiamate.quest.enums.QuestPeriod;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;

/** 퀘스트 목록 조회와 사용자별 중복 지급 방지 */
@Service
@RequiredArgsConstructor
public class QuestService {
	private final GrowthService growthService;
	private final QuestDao questDao;
	private final UserDao userDao;
	private final AppTime appTime;
	private final QuestCatalog questCatalog;
	private final QuestProgress questProgress;

	// ------------------------------------------------------------
	// 1. 목록과 상태 조회
	// ------------------------------------------------------------

	/**
	 * 1. 회원 부재 시 UNAUTHENTICATED, 한 번 읽은 시각으로 지표 계산
	 * 2. 일일과 주간에 같은 집계 결과를 사용해 회원의 목록 반환
	 */
	@Transactional(readOnly = true)
	public QuestBoard board(UUID userId) {
		User user = userDao.findById(userId).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		Instant now = appTime.now();
		var metrics = questProgress.calculate(userId, now);
		return new QuestBoard(now, page(user, QuestPeriod.DAILY, now, metrics),
				page(user, QuestPeriod.WEEKLY, now, metrics));
	}

	/**
	 * 1. 한국 날짜와 월요일로 기간 경계 확정 후 후보 추첨 및 수령 이력 조회
	 * 2. 수령 이력은 기록 수정 뒤에도 완료 유지, 나머지는 현재 실적에 따라 판정
	 * 3. 표시량은 목표까지 제한하고 오늘을 포함한 잔여 일수 반환
	 */
	private Page page(User user, QuestPeriod period, Instant now, Map<QuestMetric, Integer> metrics) {
		boolean daily = period == QuestPeriod.DAILY;
		LocalDate start = daily ? appTime.dateAt(now) : appTime.weekStartAt(now);
		LocalDate end = start.plusDays(daily ? 1 : 7);
		var draw = questCatalog.draw(user.getId(), period, start, appTime.dateAt(user.getCreatedAt()));
		var claimed = questDao.claimed(user.getId(), period, start);
		var items = draw.quests().stream().map(quest -> {
			int value = metrics.get(quest.metric());
			var status = claimed.contains(quest.id()) ? Status.CLAIMED
					: quest.completed(value) ? Status.CLAIMABLE : Status.IN_PROGRESS;
			int current = status == Status.CLAIMED ? quest.goal() : Math.min(quest.goal(), value);
			return new Item(quest.id(), quest.title(), quest.metric().unit(), current, quest.goal(), quest.reward(), status);
		}).toList();
		return new Page(period, start, appTime.dayRange(end).from(), draw.version(), draw.candidateCount(),
				items.size(), (int) ChronoUnit.DAYS.between(appTime.dateAt(now), end), items);
	}

	// ------------------------------------------------------------
	// 2. 수령 및 성장 반영
	// ------------------------------------------------------------

	/**
	 * 1. 회원 행을 잠근 뒤 시각 확정, 계정 부재 시 UNAUTHENTICATED
	 * 2. 같은 기간·버전의 수령 이력이 있으면 만료 후에도 추가 지급 없이 최초 결과 반환
	 * 3. 기간·버전 변경은 QUEST_EXPIRED, 추첨에 없는 코드는 QUEST_NOT_SELECTED
	 * 4. 현재 실적 재집계 후 미달이면 QUEST_NOT_COMPLETED
	 * 5. 수령·원장·성장을 한 트랜잭션에 저장하고 실패 시 전체 롤백
	 */
	@Transactional
	public ClaimResult claim(UUID userId, String code, ClaimRequest request) {
		User user = userDao.findByIdForUpdate(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		Instant now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		QuestPeriod period = request.periodType();
		LocalDate start = request.periodStart();
		var previous = questDao.receipt(userId, period, start, code);
		if (previous != null && previous.version().equals(request.catalogVersion())) {
			return new ClaimResult(false, previous.reward(), previous.claimedAt(), null, growthService.summary(userId, now));
		}
		if (!start.equals(period == QuestPeriod.DAILY ? appTime.dateAt(now) : appTime.weekStartAt(now))) {
			throw new BusinessException(ErrorCode.QUEST_EXPIRED);
		}
		var draw = questCatalog.draw(userId, period, start, appTime.dateAt(user.getCreatedAt()));
		if (previous != null || !draw.version().equals(request.catalogVersion())) {
			throw new BusinessException(ErrorCode.QUEST_EXPIRED);
		}
		var quest = draw.quests().stream().filter(q -> q.id().equals(code)).findFirst()
				.orElseThrow(() -> new BusinessException(ErrorCode.QUEST_NOT_SELECTED));
		int value = questProgress.calculate(userId, now).get(quest.metric());
		if (!quest.completed(value)) throw new BusinessException(ErrorCode.QUEST_NOT_COMPLETED);

		UUID claimId = UuidV7.next();
		questDao.insertClaim(claimId, userId, period, start, code, draw.version(), quest.goal(), value, quest.reward(), now);
		questDao.insertLedger(UuidV7.next(), userId, claimId, quest.reward(), now);
		var promotion = growthService.applyGrowth(userId, quest.reward(), now);
		return new ClaimResult(true, quest.reward(), now, promotion, growthService.summary(userId, now));
	}
}
```
