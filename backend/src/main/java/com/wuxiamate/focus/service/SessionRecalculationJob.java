package com.wuxiamate.focus.service;

import java.util.UUID;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.wuxiamate.focus.calculator.SessionTimeCalculator;
import com.wuxiamate.focus.dao.FocusSessionDao;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** 현재 계산기와 다른 버전으로 계산된 수련을 찾아 다시 계산하는 정기 작업 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SessionRecalculationJob {
	private static final int BATCH_SIZE = 100;

	private final FocusSessionDao focusSessionDao;
	private final SessionRecalculationService sessionRecalculationService;

	/**
	 * 1. 매일 오전 4시 30분, 서버가 여러 대면 한 곳에서만 실행
	 * 2. 계산 버전이 현재와 다른 종료 수련을 100건씩 조회
	 * 3. 한 건씩 재계산하고 실패한 건은 기록 후 다음 실행에서 재시도
	 */
	@Scheduled(cron = "${app.focus.recalculation-cron:0 30 4 * * *}", zone = "${app.zone}")
	@SchedulerLock(name = "focus-session-recalculation", lockAtMostFor = "PT1H")
	public void run() {
		UUID afterId = null;
		int count = 0;
		while (true) {
			var targets = focusSessionDao.findOutdatedCalculations(SessionTimeCalculator.VERSION, afterId, BATCH_SIZE);
			for (var target : targets) {
				try {
					sessionRecalculationService.recalculate(target.userId(), target.id());
					count++;
				} catch (RuntimeException failure) {
					log.error("수련 재계산 실패 (sessionId={})", target.id(), failure);
				}
			}
			if (targets.size() < BATCH_SIZE) {
				break;
			}
			afterId = targets.getLast().id();
		}
		if (count > 0) {
			log.info("수련 재계산 {}건 (calcVersion={})", count, SessionTimeCalculator.VERSION);
		}
	}
}
