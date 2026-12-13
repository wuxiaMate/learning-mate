package com.wuxiamate.room.scheduler;

import java.time.temporal.ChronoUnit;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.room.dao.RoomDao;

import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.core.LockAssert;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** 보관 기한이 지난 수련방 활동 정리 */
@Component
@RequiredArgsConstructor
public class RoomActivityCleanupJob {
	private final RoomDao roomDao;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 보관 기한 정리
	// ------------------------------------------------------------

	/**
	 * 1. 현재 시각에서 90일 전을 기준으로 보관 기한 계산
	 * 2. 기한 이전의 방 활동 기록 삭제
	 */
	@Scheduled(cron = "${app.rooms.activity-cleanup-cron:0 30 3 * * *}", zone = "${app.zone}")
	@SchedulerLock(name = "room-activity-cleanup")
	public void deleteExpired() {
		LockAssert.assertLocked();
		var cutoff = appTime.now().minus(90, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MICROS);
		roomDao.deleteActivitiesBefore(cutoff);
	}
}
