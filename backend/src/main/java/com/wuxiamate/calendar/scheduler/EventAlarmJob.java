package com.wuxiamate.calendar.scheduler;

import java.time.Duration;
import java.time.Instant;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.wuxiamate.calendar.dao.CalendarEventDao;
import com.wuxiamate.calendar.dto.EventAlarm;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.push.dto.PushMessage;
import com.wuxiamate.push.service.PushService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** 시작 10분 전 일정 알림 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EventAlarmJob {

	private static final Duration BEFORE = Duration.ofMinutes(10);

	private final CalendarEventDao calendarEventDao;
	private final PushService pushService;
	private final AppTime appTime;

	/**
	 * 매분 0초에 알림 발송
	 * 1. 10분 안에 시작하고 아직 알리지 않은 일정 조회
	 * 2. 일정 주인의 모든 기기에 발송
	 * 3. 한 기기라도 받았거나 받을 기기가 없으면 알림 완료 기록, 모두 실패하면 다음 분에 재시도
	 * 4. 한 일정의 오류는 기록하고 다음 일정 계속 처리
	 */
	@Scheduled(cron = "${app.calendar.alarm-cron:0 * * * * *}")
	@SchedulerLock(name = "calendar-event-alarm", lockAtLeastFor = "PT5S", lockAtMostFor = "PT5M")
	public void send() {
		if (!pushService.configured()) return;
		Instant now = appTime.now();
		for (EventAlarm alarm : calendarEventDao.findDueAlarms(now, now.plus(BEFORE))) {
			try {
				if (pushService.send(alarm.userId(), message(alarm, now))) calendarEventDao.markAlarmSent(alarm, now);
			} catch (RuntimeException exception) {
				log.error("일정 알림 실패, 다음 실행에서 재시도 ({})", exception.getClass().getSimpleName());
			}
		}
	}

	/** 1. 일정 이름을 제목으로, 남은 시간과 시작 시각을 본문으로 작성 */
	private PushMessage message(EventAlarm alarm, Instant now) {
		long minutes = Math.max(1, Math.ceilDiv(Duration.between(now, alarm.startsAt()).toSeconds(), 60));
		return new PushMessage(alarm.title(), minutes + "분 뒤 " + appTime.timeAt(alarm.startsAt()) + "에 시작해요.",
				"event-" + alarm.id(), appTime.dateAt(alarm.startsAt()));
	}
}
