# RoomInactiveHostJob.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/scheduler/RoomInactiveHostJob.java) · [전체 변경 기록](../README.md)

장기 미접속 방장의 위임 후보를 조회하고 위임이 성공하면 참여자에게 알린다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomInactiveHostJob.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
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
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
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
// … 기존 구현 생략
```
