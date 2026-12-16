# GrowthService.java · 선언부-주석

[원본](../../../backend/src/main/java/com/wuxiamate/growth/service/GrowthService.java) · [작업 기록](../README.md)

출관과 퀘스트가 공유하는 내공 잔액 및 경지 갱신 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.growth.service;

import java.time.Instant;
// 수정 · 출관과 퀘스트가 공유하는 내공 잔액 및 경지 갱신 역할을 선언에 명시했다
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.dao.UserGrowthDao;
import com.wuxiamate.growth.dto.UserGrowth;
import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.service.SessionRewardPolicy.Progress;

import lombok.RequiredArgsConstructor;

/** 출관과 퀘스트가 공유하는 내공 잔액 및 경지 갱신 */
@Service
@RequiredArgsConstructor
public class GrowthService {
	private final UserGrowthDao userGrowthDao;
	private final AppTime appTime;

	/** 누적 내공과 경지·변경 버전 및 한국 날짜별 내공 */
	public record Summary(long innerPower, Realm realm, int version, LocalDate date, long todayPower) {}

	// ------------------------------------------------------------
	// 1. 한국 날짜 기준 잔액 조회
	// ------------------------------------------------------------

	/** 1. 서버 시각으로 현재 성장 조회 기준 확정 */
	@Transactional(readOnly = true)
	public Summary summary(UUID userId) {
		return summary(userId, appTime.now());
	}
// … 기존 구현 생략
	 */
	public Summary summary(UUID userId, Instant now) {
		var date = appTime.dateAt(now);
		var range = appTime.dayRange(date);
		long todayPower = userGrowthDao.sumLedger(userId, range.from(), range.to());
		var row = userGrowthDao.findById(userId).orElseGet(() -> UserGrowth.start(userId, now));
		return new Summary(row.getInnerPower(), row.getRealm(), row.getVersion(), date, todayPower);
	}

	// ------------------------------------------------------------
	// 2. 내공과 경지 갱신
	// ------------------------------------------------------------

	/** 1. 잠근 사용자의 잔액을 조회하고 성장 행이 없는 기존 계정은 0부터 초기화
	 *  2. 지급액을 더해 상위 경지 도달 여부를 계산하고 잔액과 경지를 갱신
	 *  3. 버전 충돌 시 409 CONCURRENT_MODIFICATION으로 전체 롤백
	 *  4. 이번 지급으로 경지가 상승한 경우에만 새 경지를 반환
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public Realm applyGrowth(UUID userId, int amount, Instant now) {
		UserGrowth growth = userGrowthDao.findById(userId).orElseGet(() -> {
			UserGrowth initial = UserGrowth.start(userId, now);
			userGrowthDao.insert(initial);
			return initial;
		});
		Progress progress = SessionRewardPolicy.projectGrowth(growth.getInnerPower(), growth.getRealm(), amount);
		if (userGrowthDao.updateProgress(userId, growth.getVersion(), progress.innerPower(), progress.realm(), now) != 1) {
			throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
		}
		return progress.promoted() ? progress.realm() : null;
	}
}
```
