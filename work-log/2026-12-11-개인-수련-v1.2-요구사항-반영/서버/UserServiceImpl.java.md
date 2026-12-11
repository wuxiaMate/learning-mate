# UserServiceImpl.java

진행 중인 수련을 확정한 뒤 탈퇴 상태와 로그인 세션을 같은 트랜잭션에서 정리한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/user/service/UserServiceImpl.java)

```java
package com.wuxiamate.user.service;
public class UserServiceImpl implements UserService {

// ... 기존 구현 생략

// 추가 또는 수정
package com.wuxiamate.user.service;

import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.focus.service.SessionEndService;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ConstraintViolations;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;

// ... 기존 구현 생략

// 추가 또는 수정

	private final UserDao userDao;
	private final SocialAccountDao socialAccountDao;
	private final AppTime appTime;
	private final SessionEndService sessionEndService;

	@Transactional
	@Override
	public void withdraw(UUID userId) {
		User user = userDao.findByIdForUpdate(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
		if (user.getStatus() != User.Status.ACTIVE) {
			return;
		}
		var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		sessionEndService.endForWithdrawal(userId, now);
		user.withdraw(now);
		userDao.updateStatus(user, now);
		userDao.deleteLoginSessions(userId);
	}

	// ------------------------------------------------------------
	// 1. 사용자 정보 조회
	// ------------------------------------------------------------
```
