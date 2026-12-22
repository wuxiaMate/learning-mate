package com.wuxiamate.growth.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.growth.dto.SessionReward;

/** 내공 획득 내역 한 쪽. next가 null이면 마지막 쪽 */
public record InnerPowerHistory(List<Entry> entries, String next) {

	public enum Type {
		SESSION_REWARD, REWARD_ADJUST, QUEST_REWARD, NOT_ELIGIBLE
	}

	/**
	 * 내역 한 줄
	 * - 수련: 순공 분·배율·절기와 미지급 사유 포함. 재판정으로 바뀐 수련의 최초 지급(adjusted)은 배율 사유 생략
	 * - 재판정: 바뀐 차액과 사유(memo)
	 * - 퀘스트: title에 퀘스트 이름
	 */
	public record Entry(
			UUID id,
			Type type,
			int amount,
			Instant occurredAt,
			UUID sessionId,
			SessionKind kind,
			String title,
			Integer baseMinutes,
			BigDecimal multiplier,
			boolean goalReached,
			boolean penalized,
			SessionRewardResponse.Event event,
			SessionReward.Reason reasonCode,
			String memo,
			boolean adjusted
	) {
	}
}
