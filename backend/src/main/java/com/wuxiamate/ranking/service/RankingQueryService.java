package com.wuxiamate.ranking.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.dao.UserGrowthDao;
import com.wuxiamate.ranking.RankingPeriod;
import com.wuxiamate.ranking.dao.RankingDao;
import com.wuxiamate.ranking.dao.RankingDao.Standing;
import com.wuxiamate.ranking.dto.response.RankingResponse;
import com.wuxiamate.ranking.dto.response.RankingResponse.ChangeType;
import com.wuxiamate.ranking.dto.response.RankingResponse.EmptyReason;
import com.wuxiamate.ranking.dto.response.RankingResponse.Row;
import com.wuxiamate.room.dao.RoomDao;

import lombok.RequiredArgsConstructor;

/** 발행된 화산파 스냅숏에서 화산파 전체·합동 수련방 멤버 순위와 사용자 순위 카드를 조회하는 서비스 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class RankingQueryService {
	private static final int TOP_COUNT = 10;

	private final AppTime appTime;
	private final RankingDao rankingDao;
	private final UserGrowthDao userGrowthDao;
	private final RoomDao roomDao;

	// ------------------------------------------------------------
	// 1. 공개 순위표와 직전 대비 변동 조회
	// ------------------------------------------------------------

	/**
	 * 1. 주간은 이번 주의 집계만 조회, 누적은 가장 최근 집계와 직전 집계 조회
	 * 2. 성공 집계가 없으면 빈 목록과 NO_SNAPSHOT 반환
	 * 3. 단일 읽기 트랜잭션에서 상위 10행과 내 주변 행을 조회하고 표시 위치로 구분
	 * 4. 내 순위가 있으면 카드와 상위 비율 반환, 미진입이면 해당 사유 반환
	 */
	public RankingResponse get(UUID userId, RankingPeriod period) {
		var currentWeek = appTime.weekStartAt(appTime.now());
		var weekStart = (period == RankingPeriod.WEEK) ? currentWeek : null;
		var runs = rankingDao.recentRuns(weekStart);
		if (runs.isEmpty()) {
			return new RankingResponse(period, weekStart, null, null, List.of(), List.of(), null,
					EmptyReason.NO_SNAPSHOT);
		}

		var current = runs.getFirst();
		boolean hasCurrentWeekFocus = current.weekStart().equals(currentWeek);
		var previousSlot = runs.size() > 1 ? runs.get(1).hourSlot() : null;
		var rows = rankingDao.findVisibleStandings(current.hourSlot(), previousSlot, period, userId).stream()
				.map(standing -> row(standing, current.memberCount(), userId, hasCurrentWeekFocus))
				.toList();
		var top = rows.stream().filter(row -> row.position() <= TOP_COUNT).toList();
		var nearMe = rows.stream().filter(row -> row.position() > TOP_COUNT).toList();
		Row me = rows.stream().filter(Row::isMe).findFirst().orElse(null);
		return new RankingResponse(period, weekStart, current.capturedAt(), current.memberCount(),
				top, nearMe, me, me == null ? unranked(userId, period) : null);
	}

	// ------------------------------------------------------------
	// 2. 합동 수련방 멤버끼리의 순위표 조회
	// ------------------------------------------------------------

	/**
	 * 1. 방에 남아 있는 멤버인지 확인, 비멤버이거나 없는 방이면 404 NOT_FOUND
	 * 2. 주간은 이번 주의 집계만 조회, 누적은 가장 최근 집계와 직전 집계 조회
	 * 3. 성공 집계가 없으면 빈 목록과 NO_SNAPSHOT 반환
	 * 4. 방 멤버 범위에서 다시 매긴 순위 전체를 상위 목록으로 반환 (정원 30명 이하라 내 주변 목록 미사용)
	 * 5. 상위 비율의 분모는 랭킹 자격이 있는 방 멤버 수
	 * 6. 내 순위가 있으면 카드 반환, 미진입이면 화산파 랭킹과 같은 사유 반환
	 */
	public RankingResponse getRoom(UUID roomId, UUID userId, RankingPeriod period) {
		roomDao.findMember(roomId, userId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		var currentWeek = appTime.weekStartAt(appTime.now());
		var weekStart = (period == RankingPeriod.WEEK) ? currentWeek : null;
		var runs = rankingDao.recentRuns(weekStart);
		if (runs.isEmpty()) {
			return new RankingResponse(period, weekStart, null, null, List.of(), List.of(), null,
					EmptyReason.NO_SNAPSHOT);
		}

		var current = runs.getFirst();
		boolean hasCurrentWeekFocus = current.weekStart().equals(currentWeek);
		var previousSlot = runs.size() > 1 ? runs.get(1).hourSlot() : null;
		int memberCount = rankingDao.countRoomMembers(roomId);
		var rows = rankingDao.findRoomStandings(current.hourSlot(), previousSlot, period, roomId).stream()
				.map(standing -> row(standing, memberCount, userId, hasCurrentWeekFocus))
				.toList();
		Row me = rows.stream().filter(Row::isMe).findFirst().orElse(null);
		return new RankingResponse(period, weekStart, current.capturedAt(), memberCount,
				rows, List.of(), me, me == null ? unranked(userId, period) : null);
	}

	// ------------------------------------------------------------
	// 3. 순위 행 변환과 미진입 사유
	// ------------------------------------------------------------

	/**
	 * 1. 직전 순위에서 현재 순위를 빼 등락 계산, 직전 행이 없으면 신규 진입 처리
	 * 2. 내 행에만 집계 대상 인원 대비 순위 백분율을 올림해 포함
	 * 3. 경지와 세부 단계(하수·중수·고수), 인물 외형, 현재 점수 포함, 이전 주 집계의 주간 순공은 생략
	 */
	private Row row(Standing standing, int memberCount, UUID viewer, boolean hasCurrentWeekFocus) {
		Integer delta = standing.previousRank() == null ? null : standing.previousRank() - standing.rank();
		boolean isMe = standing.userId().equals(viewer);
		Integer topPercent = isMe ? (int) Math.ceilDiv(standing.rank() * 100L, memberCount) : null;
		return new Row(standing.position(), standing.rank(), change(delta), delta, standing.nickname(), standing.realm(),
				standing.realm().tier(standing.totalInnerPower()), standing.appearance(), standing.score(),
				hasCurrentWeekFocus ? standing.weekFocusSeconds() : null,
				isMe, topPercent);
	}

	/** 1. 변동 수치가 없으면 신규 진입, 양수는 상승, 음수는 하락, 0은 순위 유지 */
	private ChangeType change(Integer delta) {
		if (delta == null) {
			return ChangeType.NEW;
		}
		return switch (Integer.signum(delta)) {
			case 1 -> ChangeType.UP;
			case -1 -> ChangeType.DOWN;
			default -> ChangeType.SAME;
		};
	}

	/**
	 * 1. 누적 내공이 없으면 내공 미보유 사유 반환
	 * 2. 누적 내공이 있으면 주간 점수 없음 또는 다음 누적 집계 대기로 구분
	 */
	private EmptyReason unranked(UUID viewer, RankingPeriod period) {
		if (userGrowthDao.findById(viewer).filter(value -> value.getInnerPower() > 0).isEmpty()) {
			return EmptyReason.NO_INNER_POWER;
		}
		return period == RankingPeriod.WEEK ? EmptyReason.NO_WEEK_SCORE : EmptyReason.AWAITING_NEXT_SNAPSHOT;
	}
}
