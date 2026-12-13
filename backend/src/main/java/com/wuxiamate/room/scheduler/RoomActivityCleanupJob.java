package com.wuxiamate.room.scheduler;

import java.time.temporal.ChronoUnit;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.room.dao.RoomDao;

import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.core.LockAssert;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

@Component
@RequiredArgsConstructor
public class RoomActivityCleanupJob {
	private final RoomDao roomDao;
	private final AppTime appTime;

	@Scheduled(cron = "${app.rooms.activity-cleanup-cron:0 30 3 * * *}", zone = "${app.zone}")
	@SchedulerLock(name = "room-activity-cleanup")
	public void deleteExpired() {
		LockAssert.assertLocked();
		var cutoff = appTime.now().minus(90, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MICROS);
		roomDao.deleteActivitiesBefore(cutoff);
	}
}
