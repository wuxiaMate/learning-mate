# TrainingRecordService.java

[TrainingRecordService.java](../../../backend/src/main/java/com/wuxiamate/focus/service/TrainingRecordService.java)

TrainingRecordService에서 수련록 기록 수정을 처리한다.

변경된 구현을 아래에 표시했다.

```java

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.exam.dao.ExamDao;
import com.wuxiamate.focus.dao.TrainingRecordDao;
import com.wuxiamate.focus.dto.request.EditTrainingRecordRequest;
import com.wuxiamate.focus.dto.request.TrainingRecordSearch;
import com.wuxiamate.focus.dto.response.TrainingRecord;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.subject.dao.SubjectDao;
import com.wuxiamate.user.dao.UserDao;

import lombok.RequiredArgsConstructor;

@Service
```

```java
@Transactional(readOnly = true)
public class TrainingRecordService {
	private final TrainingRecordDao dao;
	private final AppTime time;
	private final UserDao userDao;
	private final SubjectDao subjectDao;
	private final ExamDao examDao;

	@Transactional
	public TrainingRecord edit(UUID userId, UUID id, EditTrainingRecordRequest request) {
		userDao.findByIdForUpdate(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		TrainingRecord current = ownedRecord(userId, id);
		if (request.subjectId() != null && subjectDao.findByIdAndUserId(request.subjectId(), userId).isEmpty()) {
			throw new BusinessException(ErrorCode.SUBJECT_NOT_FOUND);
		}
		if (request.examId() != null && !request.examId().equals(current.examId())
				&& !examDao.existsVisible(request.examId(), userId)) {
			throw new BusinessException(ErrorCode.EXAM_NOT_FOUND);
		}
		dao.edit(userId, id, request, time.now());
		return ownedRecord(userId, id);
	}

	public TrainingRecord.Detail detail(UUID userId, UUID id) {
		return new TrainingRecord.Detail(ownedRecord(userId, id), dao.findSegments(id), dao.findEvents(id));
	}
```
