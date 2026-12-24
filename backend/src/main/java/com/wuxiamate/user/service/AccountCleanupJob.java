package com.wuxiamate.user.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

@Component
@RequiredArgsConstructor
@Slf4j
public class AccountCleanupJob {
	private final AppTime appTime;
	private final UserDao userDao;
	private final AccountPurgeService accountPurgeService;

	@Scheduled(cron = "${app.accounts.cleanup-cron:0 0 4 * * *}", zone = "${app.zone}")
	@SchedulerLock(name = "withdrawn-account-cleanup", lockAtLeastFor = "PT1M", lockAtMostFor = "PT1H")
	public void cleanup() {
		var cutoff = appTime.now().minus(User.RECOVERY_PERIOD);
		String after = "";
		while (true) {
			var batch = userDao.findExpired(cutoff, after);
			if (batch.isEmpty()) return;
			for (User user : batch) {
				after = user.getId().toString();
				try {
					// 삭제 직전에 행 잠금 후 탈퇴 상태와 신청 시각을 다시 확인한다.
					accountPurgeService.purgeWithdrawn(user.getId(), user.getWithdrawnAt());
				} catch (RuntimeException ex) {
					log.error("탈퇴 계정 정리 실패, 다음 실행에서 재시도 ({})", ex.getClass().getSimpleName());
				}
			}
		}
	}
}
