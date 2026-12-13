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

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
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
// … 기존 구현 생략
```
