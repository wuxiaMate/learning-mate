# SessionRewardService.java · 선언부-주석

[원본](../../../backend/src/main/java/com/wuxiamate/growth/service/SessionRewardService.java) · [작업 기록](../README.md)

SessionRewardService.java의 성장 서비스 필드 이름을 타입에 맞췄다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.growth.service;
// … 기존 구현 생략
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
// … 기존 구현 생략
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
// … 기존 구현 생략
import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.dao.SessionRewardDao;
import com.wuxiamate.growth.dto.SessionReward;
import com.wuxiamate.growth.dto.SessionReward.Status;
import com.wuxiamate.growth.dto.request.SessionRewardPreviewRequest;
import com.wuxiamate.growth.dto.response.SessionRewardPreviewResponse;
import com.wuxiamate.growth.dto.response.SessionRewardResponse;
import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.service.SessionRewardPolicy.Decision;
import com.wuxiamate.growth.service.SessionRewardPolicy.Progress;
import com.wuxiamate.user.dao.UserDao;
// … 기존 구현 생략
import lombok.RequiredArgsConstructor;
// … 기존 구현 생략
public class SessionRewardService {
	private final UserDao userDao;
	private final FocusSessionDao focusSessionDao;
	private final SessionRewardDao rewardDao;
// 수정 · SessionRewardService.java의 성장 서비스 필드 이름을 타입에 맞췄다
	private final GrowthService growthService;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 출관 보상 미리보기
	// ------------------------------------------------------------
// … 기존 구현 생략
	public SessionRewardResponse settle(UUID userId, UUID sessionId) {
		userDao.findByIdForUpdate(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
// … 기존 구현 생략
		Decision decision = decideConfirmedResult(session);
		Instant now = appTime.now();
		Realm promotion = null;
		if (decision.amount() > 0) {
			promotion = growthService.applyGrowth(userId, decision.amount(), now);
		}
		SessionReward reward = new SessionReward(UuidV7.next(), sessionId, userId,
				decision.amount() > 0 ? Status.GRANTED : Status.NOT_ELIGIBLE, decision.amount(),
				decision.baseMinutes(), decision.multiplier(), decision.goalReached(), decision.penalized(),
				decision.reason(), promotion);
```
