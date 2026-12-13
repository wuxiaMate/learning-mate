# RoomActivityCleanupJob.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/scheduler/RoomActivityCleanupJob.java) · [전체 변경 기록](../README.md)

예약 시각에 보존 기간이 지난 방 활동을 정리한다. 기존 스케줄과 분산 잠금 이름을 유지했다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomActivityCleanupJob.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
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
```
