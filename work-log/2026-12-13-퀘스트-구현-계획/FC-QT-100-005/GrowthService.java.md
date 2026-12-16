# GrowthService.java · FC-QT-100-005

[원본](../../../backend/src/main/java/com/wuxiamate/growth/service/GrowthService.java) · [작업 기록](../README.md)

사용자 행을 잠근 트랜잭션 안에서 잔액·경지와 버전을 함께 갱신한다. 수령 재검증과 원장·내공 단일 지급 구현에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 사용자 행을 잠근 트랜잭션 안에서 잔액·경지와 버전을 함께 갱신한다
package com.wuxiamate.growth.service;

import java.time.Instant;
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

	public record Summary(long innerPower, Realm realm, int version) {}

	public Summary summary(UUID userId) {
		return growthDao.findById(userId)
				.map(row -> new Summary(row.getInnerPower(), row.getRealm(), row.getVersion()))
				.orElse(new Summary(0, Realm.SAMRYU, 0));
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
