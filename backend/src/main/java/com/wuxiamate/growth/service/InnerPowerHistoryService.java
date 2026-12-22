package com.wuxiamate.growth.service;

import java.time.DateTimeException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.growth.dao.InnerPowerHistoryDao;
import com.wuxiamate.growth.dao.InnerPowerHistoryDao.Row;
import com.wuxiamate.growth.dto.response.InnerPowerHistory;
import com.wuxiamate.growth.dto.response.InnerPowerHistory.Entry;
import com.wuxiamate.growth.dto.response.InnerPowerHistory.Type;
import com.wuxiamate.growth.dto.response.SessionRewardResponse.Event;
import com.wuxiamate.quest.service.QuestCatalog;

import lombok.RequiredArgsConstructor;

/** 내공을 언제, 왜 얻었는지 보여 주는 내역 조회 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InnerPowerHistoryService {
	private static final int PAGE_SIZE = 20;
	private static final String CURSOR_SEPARATOR = "_";

	private final InnerPowerHistoryDao innerPowerHistoryDao;
	private final QuestCatalog questCatalog;

	/**
	 * 내역 한 쪽 조회
	 * 1. 이어 볼 위치가 있으면 시각과 ID로 해석, 형식이 틀리면 400 VALIDATION_FAILED
	 * 2. 한 건 더 조회해 다음 쪽이 있는지 확인하고 최신순 20건 반환
	 * 3. 다음 쪽이 있으면 마지막 항목의 위치를 next로 반환
	 */
	public InnerPowerHistory find(UUID userId, String before) {
		Instant beforeAt = null;
		UUID beforeId = null;
		if (before != null) {
			var parts = before.split(CURSOR_SEPARATOR, 2);
			try {
				beforeAt = Instant.parse(parts[0]);
				beforeId = UUID.fromString(parts[parts.length - 1]);
			} catch (DateTimeException | IllegalArgumentException invalid) {
				throw new BusinessException(ErrorCode.VALIDATION_FAILED);
			}
		}
		List<Row> rows = innerPowerHistoryDao.find(userId, beforeAt, beforeId, PAGE_SIZE + 1);
		boolean more = rows.size() > PAGE_SIZE;
		var page = more ? rows.subList(0, PAGE_SIZE) : rows;
		String next = more ? page.getLast().occurredAt() + CURSOR_SEPARATOR + page.getLast().id() : null;
		return new InnerPowerHistory(page.stream().map(this::entry).toList(), next);
	}

	/**
	 * 1. 퀘스트는 수령 당시 목록의 이름을 제목으로 사용
	 * 2. 재판정된 수련의 최초 지급은 지금 배율과 맞지 않으므로 배율·절기 사유 생략
	 */
	private Entry entry(Row row) {
		boolean quest = row.type() == Type.QUEST_REWARD;
		boolean reasoned = row.type() != Type.REWARD_ADJUST && !row.adjusted() && !quest;
		return new Entry(row.id(), row.type(), row.amount(), row.occurredAt(), row.sessionId(), row.kind(),
				quest ? questCatalog.title(row.questVersion(), row.questCode()) : row.title(),
				reasoned ? row.baseMinutes() : null, reasoned ? row.multiplier() : null,
				reasoned && row.goalReached(), reasoned && row.penalized(),
				reasoned ? Event.of(row.eventCode(), row.eventMultiplier()) : null,
				reasoned ? row.reasonCode() : null, row.memo(), row.adjusted());
	}
}
