# PlanShiftService.java

겹치는 미수련 계획을 순서대로 이동하고 현재 계획과 이미 수련한 계획은 유지한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/plan/service/PlanShiftService.java)

```java
// 추가 또는 수정
package com.wuxiamate.plan.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.plan.dao.PlanDao;
import com.wuxiamate.plan.dto.Plan;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PlanShiftService {
	private final PlanDao planDao;

	/** 출관 트랜잭션이 이미 잠근 사용자 계획을 원래 순서대로 이동한다. */
	@Transactional(propagation = Propagation.MANDATORY)
	public int shift(FocusSession session, Instant endedAt, Instant now) {
		List<Plan> plans = planDao.findEndingAfter(session.getUserId(), session.getStartedAt());
		List<Plan> fixed = plans.stream().filter(plan -> isFixed(plan, session)).toList();
		Instant nextStart = endedAt;
		int count = 0;
		for (Plan plan : plans) {
			if (!plan.startsAt().isBefore(nextStart)) {
				break;
			}
			if (isFixed(plan, session)) {
				continue;
			}
			Duration duration = Duration.between(plan.startsAt(), plan.endsAt());
			for (Plan reserved : fixed) {
				if (nextStart.isBefore(reserved.endsAt()) && nextStart.plus(duration).isAfter(reserved.startsAt())) {
					nextStart = reserved.endsAt();
				}
			}
			Instant end = nextStart.plus(duration);
			if (planDao.shiftAfterTraining(session.getUserId(), plan.id(), nextStart, end, session.getId(), now) != 1) {
				throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
			}
			nextStart = end;
			count++;
		}
		return count;
	}

	private boolean isFixed(Plan plan, FocusSession session) {
		return plan.id().equals(session.getPlanId()) || plan.hasTraining();
	}
}
```
