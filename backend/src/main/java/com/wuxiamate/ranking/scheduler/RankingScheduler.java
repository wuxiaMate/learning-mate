package com.wuxiamate.ranking.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.wuxiamate.ranking.service.RankingSnapshotService;

import lombok.RequiredArgsConstructor;

/** 서비스 시간대를 따르는 랭킹 집계·정리 일정. 설정으로 실행 중지 가능 */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "app.ranking.scheduling-enabled", matchIfMissing = true)
@RequiredArgsConstructor
public class RankingScheduler {
	private final RankingSnapshotService rankingSnapshotService;

	/** 1. 매시 정각 누적·주간 랭킹의 통합 집계 실행 */
	@Scheduled(cron = "0 0 * * * *", zone = "${app.zone}")
	public void capture() {
		rankingSnapshotService.capture();
	}

	/** 1. 매일 오전 3시 15분 보관 기한을 넘긴 집계 정리 실행 */
	@Scheduled(cron = "0 15 3 * * *", zone = "${app.zone}")
	public void deleteExpired() {
		rankingSnapshotService.deleteExpired();
	}
}
