package com.wuxiamate.ranking.service;

import java.time.temporal.ChronoUnit;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.ranking.RankingPeriod;
import com.wuxiamate.ranking.dao.RankingDao;
import com.wuxiamate.ranking.dao.RankingDao.Run;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** 누적·주간 랭킹을 한 트랜잭션에서 발행하고 만료 집계를 정리하는 서비스 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RankingSnapshotService {
	private static final int INSERT_BATCH_SIZE = 500;

	private final AppTime appTime;
	private final RankingDao rankingDao;

	// ------------------------------------------------------------
	// 1. 랭킹 집계 발행 및 보관
	// ------------------------------------------------------------

	/**
	 * 1. 실제 집계 시각, 정각 슬롯, 한국 날짜 기준 주 시작일과 랭킹 대상 인원 확정
	 * 2. 집계 메타데이터 저장, 시간 슬롯 기본 키 중복이면 기존 집계를 유지하고 false 반환
	 * 3. 누적·주간 행을 분할 저장한 뒤 집계 로그 기록과 true 반환
	 * 4. 순위 계산 또는 행 저장 실패 시 예외 전파로 메타데이터와 전체 순위 행 롤백
	 */
	@Transactional(isolation = Isolation.REPEATABLE_READ)
	public boolean capture() {
		long started = System.nanoTime();
		var capturedAt = appTime.now().truncatedTo(ChronoUnit.MICROS);
		var hourSlot = capturedAt.truncatedTo(ChronoUnit.HOURS);
		var weekStart = appTime.weekStartAt(capturedAt);
		try {
			rankingDao.insertRun(new Run(hourSlot, capturedAt, weekStart, rankingDao.countEligibleMembers()));
		} catch (DuplicateKeyException duplicate) {
			return false;
		}
		var rows = rankingDao.rankMembers(appTime.dayRange(weekStart).from(), capturedAt);
		for (int i = 0; i < rows.size(); i += INSERT_BATCH_SIZE) {
			rankingDao.insertRows(hourSlot, rows.subList(i, Math.min(rows.size(), i + INSERT_BATCH_SIZE)));
		}
		long weekRows = rows.stream().filter(row -> row.period() == RankingPeriod.WEEK).count();
		log.info("화산파 랭킹 집계 slot={} totalRows={} weekRows={} durationMs={}",
				hourSlot, rows.size() - weekRows, weekRows, (System.nanoTime() - started) / 1_000_000);
		return true;
	}

	/** 1. 서버 시각 기준 7일을 초과한 집계를 삭제하고 외래 키 연쇄 삭제로 순위 행 정리 */
	@Transactional
	public int deleteExpired() {
		return rankingDao.deleteOlderThan(appTime.now().minus(7, ChronoUnit.DAYS));
	}
}
