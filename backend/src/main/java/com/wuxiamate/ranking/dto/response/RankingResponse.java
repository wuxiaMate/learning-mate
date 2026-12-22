package com.wuxiamate.ranking.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.enums.RealmTier;
import com.wuxiamate.ranking.RankingPeriod;

/** 집계 시각, 상위 목록, 내 주변 순위와 내 순위 카드 응답 */
public record RankingResponse(RankingPeriod period, LocalDate periodStart, Instant capturedAt, Integer memberCount,
		List<Row> top, List<Row> nearMe, Row me, EmptyReason emptyReason) {

	/** 공동 순위와 표시 위치, 직전 대비 변동과 성장 정보, 회원이 고른 인물 외형. 상위 비율은 내 행에만 포함 */
	public record Row(int position, int rank, ChangeType changeType, Integer rankDelta, String nickname,
			Realm realmCode, RealmTier realmTier, Realm appearanceCode, long score, Long weekFocusSeconds, boolean isMe, Integer topPercent) {
	}

	/** 직전 집계 대비 신규 진입·상승·하락·유지 상태 */
	public enum ChangeType {
		NEW, UP, DOWN, SAME
	}

	/** 집계 없음 또는 순위 미진입 상태의 화면 표시 사유 */
	public enum EmptyReason {
		NO_SNAPSHOT, NO_INNER_POWER, NO_WEEK_SCORE, AWAITING_NEXT_SNAPSHOT
	}
}
