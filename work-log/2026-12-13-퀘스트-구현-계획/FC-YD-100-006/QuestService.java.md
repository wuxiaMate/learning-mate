# QuestService.java · FC-YD-100-006

[원본](../../../backend/src/main/java/com/wuxiamate/quest/service/QuestService.java) · [작업 기록](../README.md)

지급과 같은 시각으로 합계를 반환한다. 한국 날짜별 지급 원장으로 연무장 오늘 내공 표시에 사용한다.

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
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.growth.service.GrowthService;
import com.wuxiamate.quest.dto.request.ClaimRequest;
import com.wuxiamate.quest.dto.response.ClaimResult;
import com.wuxiamate.quest.dao.QuestDao;
import com.wuxiamate.quest.dto.response.QuestBoard;
import com.wuxiamate.quest.dto.response.QuestBoard.*;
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
		User user = users.findByIdForUpdate(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
// … 기존 구현 생략
		QuestPeriod period = request.periodType();
		LocalDate start = request.periodStart();
		var previous = dao.receipt(userId, period, start, code);
		if (previous != null && previous.version().equals(request.catalogVersion())) {
// 수정 · 지급과 같은 시각으로 합계를 반환한다
			return new ClaimResult(false, previous.reward(), previous.claimedAt(), null, growth.summary(userId, now));
		}
		if (!start.equals(period == QuestPeriod.DAILY ? time.dateAt(now) : time.weekStartAt(now))) {
			throw new BusinessException(ErrorCode.QUEST_EXPIRED);
		}
		var draw = catalog.draw(userId, period, start, time.dateAt(user.getCreatedAt()));
// … 기존 구현 생략
		UUID claimId = UuidV7.next();
		dao.insertClaim(claimId, userId, period, start, code, draw.version(), quest.goal(), value, quest.reward(), now);
		dao.insertLedger(UuidV7.next(), userId, claimId, quest.reward(), now);
		var promotion = growth.applyGrowth(userId, quest.reward(), now);
		return new ClaimResult(true, quest.reward(), now, promotion, growth.summary(userId, now));
	}
}
```
