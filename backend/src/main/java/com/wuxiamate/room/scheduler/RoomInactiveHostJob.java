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

/** 장기 미접속 방장의 권한 위임 작업 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RoomInactiveHostJob {
	private final RoomDao roomDao;
	private final RoomAdministration administration;
	private final RoomSignalHandler signals;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 비활성 방장 위임
	// ------------------------------------------------------------

	/**
	 * 1. 30일 동안 비활성인 방장의 방과 최근 활동 후보 조회
	 * 2. 위임이 성공한 방에 변경 알림, 예외 시 해당 방의 실패를 기록하고 다음 방 처리
	 */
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
