package com.wuxiamate.quest.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.growth.service.GrowthService;
import com.wuxiamate.quest.dto.request.ClaimRequest;
import com.wuxiamate.quest.dto.response.ClaimResult;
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
	private final GrowthService growth;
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

	@Transactional
	public ClaimResult claim(UUID userId, String code, ClaimRequest request) {
		User user = users.findByIdForUpdate(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		Instant now = time.now().truncatedTo(ChronoUnit.MICROS);
		QuestPeriod period = request.periodType();
		LocalDate start = request.periodStart();
		var previous = dao.receipt(userId, period, start, code);
		if (previous != null && previous.version().equals(request.catalogVersion())) {
			return new ClaimResult(false, previous.reward(), previous.claimedAt(), null, growth.summary(userId, now));
		}
		if (!start.equals(period == QuestPeriod.DAILY ? time.dateAt(now) : time.weekStartAt(now))) {
			throw new BusinessException(ErrorCode.QUEST_EXPIRED);
		}
		var draw = catalog.draw(userId, period, start, time.dateAt(user.getCreatedAt()));
		if (previous != null || !draw.version().equals(request.catalogVersion())) {
			throw new BusinessException(ErrorCode.QUEST_EXPIRED);
		}
		var quest = draw.quests().stream().filter(q -> q.id().equals(code)).findFirst()
				.orElseThrow(() -> new BusinessException(ErrorCode.QUEST_NOT_SELECTED));
		int value = progress.calculate(userId, now).get(quest.metric());
		if (!quest.completed(value)) throw new BusinessException(ErrorCode.QUEST_NOT_COMPLETED);

		UUID claimId = UuidV7.next();
		dao.insertClaim(claimId, userId, period, start, code, draw.version(), quest.goal(), value, quest.reward(), now);
		dao.insertLedger(UuidV7.next(), userId, claimId, quest.reward(), now);
		var promotion = growth.applyGrowth(userId, quest.reward(), now);
		return new ClaimResult(true, quest.reward(), now, promotion, growth.summary(userId, now));
	}
}
