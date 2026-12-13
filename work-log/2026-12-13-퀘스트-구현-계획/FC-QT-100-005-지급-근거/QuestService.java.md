# QuestService.java · FC-QT-100-005-지급-근거

[원본](../../../backend/src/main/java/com/wuxiamate/quest/service/QuestService.java) · [작업 기록](../README.md)

선정된 목록에서 지표명을 결정한다. 지급 지표 보존과 성장 저장 실패 롤백 검증에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.service;
// … 기존 구현 생략
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
// … 기존 구현 생략
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
// … 기존 구현 생략
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.service.GrowthService;
import com.wuxiamate.quest.dao.QuestDao;
import com.wuxiamate.quest.dto.request.ClaimRequest;
import com.wuxiamate.quest.dto.response.ClaimResult;
import com.wuxiamate.quest.dto.response.QuestBoard.*;
import com.wuxiamate.quest.dto.response.QuestBoard;
import com.wuxiamate.quest.enums.QuestMetric;
import com.wuxiamate.quest.enums.QuestPeriod;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;
// … 기존 구현 생략
import lombok.RequiredArgsConstructor;
// … 기존 구현 생략
public class QuestService {
// … 기존 구현 생략
	public ClaimResult claim(UUID userId, String code, ClaimRequest request) {
		User user = userDao.findByIdForUpdate(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
// … 기존 구현 생략
		int value = questProgress.calculate(userId, now).get(quest.metric());
		if (!quest.completed(value)) throw new BusinessException(ErrorCode.QUEST_NOT_COMPLETED);

		UUID claimId = UuidV7.next();
// 수정 · 선정된 목록에서 지표명을 결정한다
		questDao.insertClaim(claimId, userId, period, start, code, draw.version(),
				quest.metric().name(), quest.goal(), value, quest.reward(), now);
		questDao.insertLedger(UuidV7.next(), userId, claimId, quest.reward(), now);
		var promotion = growthService.applyGrowth(userId, quest.reward(), now);
		return new ClaimResult(true, quest.reward(), now, promotion, growthService.summary(userId, now));
	}
}
```
