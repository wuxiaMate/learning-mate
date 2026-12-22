package com.wuxiamate.growth.scheduler;

import java.util.List;
import java.util.UUID;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.dao.SessionRewardDao;
import com.wuxiamate.growth.dao.SessionRewardDao.Target;
import com.wuxiamate.growth.service.SessionRewardService;
import com.wuxiamate.growth.service.SolarTermService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** 절기 날짜 갱신과 출관 보상 재판정 정기 작업 */
@Component
@RequiredArgsConstructor
@Slf4j
public class GrowthMaintenanceJob {
	private static final int BATCH_SIZE = 100;

	private final SolarTermService solarTermService;
	private final SessionRewardService sessionRewardService;
	private final SessionRewardDao sessionRewardDao;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 24절기 날짜 갱신
	// ------------------------------------------------------------

	/**
	 * 1. 매일 오전 4시 20분 실행. 올해와, 12월 1일부터는 다음 해 절기 갱신 (받을 때까지 매일 재시도)
	 * 2. 절기 여부가 바뀐 날짜에 끝난 수련의 보상 재판정
	 */
	@Scheduled(cron = "${app.solar-terms.cron:0 20 4 * * *}", zone = "${app.zone}")
	@SchedulerLock(name = "solar-term-refresh", lockAtMostFor = "PT1H")
	public void refreshSolarTerms() {
		for (var date : solarTermService.refresh()) {
			var day = appTime.dayRange(date);
			int adjusted = rejudge(sessionRewardDao.findEndedBetween(day.from(), day.to()), "절기 날짜 변경");
			log.info("절기 날짜 변경 {} 재판정 {}건 조정", date, adjusted);
		}
	}

	// ------------------------------------------------------------
	// 2. 보상 규칙 변경 재판정
	// ------------------------------------------------------------

	/**
	 * 1. 매일 오전 4시 40분 실행. 현재 규칙 버전과 다른 판정을 100건씩 조회
	 * 2. 한 건씩 재판정, 실패한 건은 기록 후 다음 실행에서 재시도
	 */
	@Scheduled(cron = "${app.rewards.rejudge-cron:0 40 4 * * *}", zone = "${app.zone}")
	@SchedulerLock(name = "session-reward-rejudge", lockAtMostFor = "PT1H")
	public void rejudgeOutdatedRewards() {
		String version = SessionRewardService.RULE_VERSION;
		UUID afterId = null;
		int adjusted = 0;
		while (true) {
			var targets = sessionRewardDao.findOutdated(version, afterId, BATCH_SIZE);
			adjusted += rejudge(targets, "보상 규칙 변경 (" + version + ")");
			if (targets.size() < BATCH_SIZE) {
				break;
			}
			afterId = targets.getLast().id();
		}
		if (adjusted > 0) {
			log.info("보상 재판정으로 내공 조정 {}건 (ruleVersion={})", adjusted, version);
		}
	}

	/** 1. 판정을 한 건씩 별도 트랜잭션으로 재판정하고 지급량이 바뀐 건수 반환 */
	private int rejudge(List<Target> targets, String cause) {
		int adjusted = 0;
		for (Target target : targets) {
			try {
				if (sessionRewardService.rejudge(target.userId(), target.sessionId(), cause)) {
					adjusted++;
				}
			} catch (RuntimeException failure) {
				log.error("보상 재판정 실패 (sessionId={})", target.sessionId(), failure);
			}
		}
		return adjusted;
	}
}
