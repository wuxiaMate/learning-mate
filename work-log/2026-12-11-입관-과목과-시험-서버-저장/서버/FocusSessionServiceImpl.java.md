# FocusSessionServiceImpl.java

[FocusSessionServiceImpl.java](../../../backend/src/main/java/com/wuxiamate/focus/service/FocusSessionServiceImpl.java)

FocusSessionServiceImpl에서 입관 과목과 시험 서버 저장을 처리한다.

변경된 구현을 아래에 표시했다.

```java
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.exam.dao.ExamDao;
import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.dao.SessionEventDao;
import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.dto.FocusSession;
```

```java
import com.wuxiamate.global.exception.ConstraintViolations;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.plan.dao.PlanDao;
import com.wuxiamate.plan.dto.Plan;
import com.wuxiamate.subject.dao.SubjectDao;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;
```

```java
	private final UserDao userDao;
	private final FocusSessionDao focusSessionDao;
	private final SessionEventDao sessionEventDao;
	private final PlanDao planDao;
	private final SubjectDao subjectDao;
	private final ExamDao examDao;
	private final AppTime appTime;
	private final SessionResultService sessionResultService;

	@Transactional(readOnly = true)
```

```java
				|| !request.placeCode().supports(request.kind())) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		UUID planId = request.planId();
		Plan plan = planId == null ? null : planDao.findVisible(userId, planId)
				.orElseThrow(() -> new BusinessException(ErrorCode.PLAN_NOT_FOUND));
		UUID subjectId = request.subjectId();
		UUID examId = request.examId();
		if (subjectId != null && subjectDao.findByIdAndUserId(subjectId, userId).isEmpty()) {
			throw new BusinessException(ErrorCode.SUBJECT_NOT_FOUND);
		}
		if (examId != null && (plan == null || !examId.equals(plan.examId()))
				&& !examDao.existsUpcoming(examId, userId, appTime.dateAt(now))) {
			throw new BusinessException(ErrorCode.EXAM_NOT_FOUND);
		}

		int roundNo = focusSessionDao.findLatestRoundNo(userId) + 1;
		FocusSession session = FocusSession.start(
				user, roundNo, request.clientKey(), request.kind(), request.title(), request.targetSeconds(),
				request.placeCode(), request.clientDeviceId(), request.clientPlatform(), request.clientAppVersion(),
				startedAt, now, planId, subjectId, examId);
		try {
			focusSessionDao.insert(session);
		} catch (DuplicateKeyException ex) {
			if ("uk_focus_sessions_one_active".equals(ConstraintViolations.nameOf(ex))) {
```
