# SessionRewardService.java · FC-QT-100-005

[원본](../../../backend/src/main/java/com/wuxiamate/growth/service/SessionRewardService.java) · [작업 기록](../README.md)

출관 보상도 같은 성장 갱신을 호출한다. 수령 재검증과 원장·내공 단일 지급 구현에 사용한다.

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
// 수정 · 출관 보상도 같은 성장 갱신을 호출한다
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
	private final GrowthService growth;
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
			promotion = growth.applyGrowth(userId, decision.amount(), now);
		}
		SessionReward reward = new SessionReward(UuidV7.next(), sessionId, userId,
				decision.amount() > 0 ? Status.GRANTED : Status.NOT_ELIGIBLE, decision.amount(),
				decision.baseMinutes(), decision.multiplier(), decision.goalReached(), decision.penalized(),
				decision.reason(), promotion);
// … 기존 구현 생략
	private Decision decideConfirmedResult(FocusSession session) {
		if (session.getStatus() == SessionStatus.DISCARDED) {
			return SessionRewardPolicy.discarded();
// … 기존 구현 생략
			throw new BusinessException(ErrorCode.SESSION_REWARD_NOT_READY);
		}
		return SessionRewardPolicy.calculate(session.getKind(), focus, target, rate);
	}

	// ------------------------------------------------------------
	// 3. 출관 보상 조회
	// ------------------------------------------------------------

	/** 1. 사용자 소유의 저장된 보상 반환. 타인 수련이나 미정산이면 404 SESSION_REWARD_NOT_FOUND */
```
