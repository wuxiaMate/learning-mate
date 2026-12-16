# GrowthService.java · FC-YD-100-006

[원본](../../../backend/src/main/java/com/wuxiamate/growth/service/GrowthService.java) · [작업 기록](../README.md)

요청 시각 기준으로 날짜와 오늘 내공을 포함한다. 한국 날짜별 지급 원장으로 연무장 오늘 내공 표시에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.growth.service;

import java.time.Instant;
// 수정 · 요청 시각 기준으로 날짜와 오늘 내공을 포함한다
import java.time.LocalDate;

import com.wuxiamate.global.time.AppTime;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.growth.dao.UserGrowthDao;
import com.wuxiamate.growth.dto.UserGrowth;
import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.service.SessionRewardPolicy.Progress;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GrowthService {
	private final UserGrowthDao growthDao;
	private final AppTime appTime;

	public record Summary(long innerPower, Realm realm, int version, LocalDate date, long todayPower) {}

	/** 1. 서버 시각으로 현재 성장 조회 기준 확정 */
	@Transactional(readOnly = true)
	public Summary summary(UUID userId) {
		return summary(userId, appTime.now());
	}

	/**
	 * 1. 요청 시각의 한국 날짜를 UTC 범위로 변환해 해당 날짜 원장 합산
	 * 2. 성장 행이 없는 기존 회원은 삼류·잔액 0으로 표시
	 */
	public Summary summary(UUID userId, Instant now) {
		var date = appTime.dateAt(now);
		var range = appTime.dayRange(date);
		long todayPower = growthDao.sumLedger(userId, range.from(), range.to());
		var row = growthDao.findById(userId).orElseGet(() -> UserGrowth.start(userId, now));
		return new Summary(row.getInnerPower(), row.getRealm(), row.getVersion(), date, todayPower);
	}

	/** 1. 잠근 사용자의 잔액을 조회하고 성장 행이 없는 기존 계정은 0부터 초기화
	 *  2. 지급액을 더해 상위 경지 도달 여부를 계산하고 잔액과 경지를 갱신
	 *  3. 버전 충돌 시 409 CONCURRENT_MODIFICATION으로 전체 롤백
	 *  4. 이번 지급으로 경지가 상승한 경우에만 새 경지를 반환
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public Realm applyGrowth(UUID userId, int amount, Instant now) {
		UserGrowth growth = growthDao.findById(userId).orElseGet(() -> {
			UserGrowth initial = UserGrowth.start(userId, now);
			growthDao.insert(initial);
			return initial;
		});
		Progress progress = SessionRewardPolicy.projectGrowth(growth.getInnerPower(), growth.getRealm(), amount);
		if (growthDao.updateProgress(userId, growth.getVersion(), progress.innerPower(), progress.realm(), now) != 1) {
			throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
		}
		return progress.promoted() ? progress.realm() : null;
	}
}
```
