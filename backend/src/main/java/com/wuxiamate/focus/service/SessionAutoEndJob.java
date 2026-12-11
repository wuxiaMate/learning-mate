package com.wuxiamate.focus.service;

import java.time.Duration;
import java.util.UUID;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.dao.FocusSessionDao.AutoEndCandidate;
import com.wuxiamate.global.time.AppTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.core.LockAssert;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

@Component
@RequiredArgsConstructor
@Slf4j
public class SessionAutoEndJob {
	private static final Duration TIMEOUT = Duration.ofHours(1);
	private static final int BATCH_SIZE = 100;

	private final AppTime appTime;
	private final FocusSessionDao focusSessionDao;
	private final SessionEndService sessionEndService;

	@Scheduled(cron = "${app.focus.auto-end-cron:0 * * * * *}")
	@SchedulerLock(name = "focus-session-auto-end")
	public void run() {
		LockAssert.assertLocked();
		var cutoff = appTime.now().minus(TIMEOUT);
		UUID afterId = null;
		while (true) {
			var candidates = focusSessionDao.findAutoEndCandidates(cutoff, afterId, BATCH_SIZE);
			for (AutoEndCandidate candidate : candidates) {
				try {
					sessionEndService.endExpired(candidate.userId(), candidate.id(), cutoff);
				} catch (RuntimeException failure) {
					log.error("수련 자동 종료 실패 (sessionId={})", candidate.id(), failure);
				}
			}
			if (candidates.size() < BATCH_SIZE) {
				return;
			}
			afterId = candidates.getLast().id();
		}
	}
}
