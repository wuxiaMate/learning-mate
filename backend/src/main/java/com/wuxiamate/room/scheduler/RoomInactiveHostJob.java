package com.wuxiamate.room.scheduler;

import java.time.temporal.ChronoUnit;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.service.RoomAdministration;
import com.wuxiamate.room.websocket.RoomSignalHandler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.core.LockAssert;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

@Component
@RequiredArgsConstructor
@Slf4j
public class RoomInactiveHostJob {
	private final RoomDao roomDao;
	private final RoomAdministration administration;
	private final RoomSignalHandler signals;
	private final AppTime appTime;

	@Scheduled(cron = "${app.rooms.inactive-host-cron:0 40 3 * * *}", zone = "${app.zone}")
	@SchedulerLock(name = "room-inactive-host")
	public void delegate() {
		LockAssert.assertLocked();
		var cutoff = appTime.now().minus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MICROS);
		for (var roomId : roomDao.findInactiveHostRooms(cutoff)) {
			try {
				for (var candidate : roomDao.findRecentHostCandidates(roomId, cutoff)) {
					if (administration.delegateInactiveHost(roomId, candidate, cutoff)) {
						signals.notifyChanged(roomId);
						break;
					}
				}
			} catch (RuntimeException cause) {
				log.error("미접속 방장 위임 실패 (roomId={})", roomId, cause);
			}
		}
	}
}
