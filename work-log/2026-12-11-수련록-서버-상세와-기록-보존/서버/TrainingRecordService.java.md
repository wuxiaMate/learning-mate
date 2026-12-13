# TrainingRecordService.java

[TrainingRecordService.java](../../../backend/src/main/java/com/wuxiamate/focus/service/TrainingRecordService.java)

TrainingRecordService에서 수련록 서버 상세와 기록 보존을 처리한다.

변경된 구현을 아래에 표시했다.

```java
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.dao.TrainingRecordDao;
import com.wuxiamate.focus.dto.response.TrainingRecord;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;

import lombok.RequiredArgsConstructor;

```

```java
public class TrainingRecordService {
	private final TrainingRecordDao dao;
	private final AppTime time;

	public TrainingRecord.Detail detail(UUID userId, UUID id) {
		return new TrainingRecord.Detail(ownedRecord(userId, id), dao.findSegments(id), dao.findEvents(id));
	}

	private TrainingRecord ownedRecord(UUID userId, UUID id) {
		TrainingRecord record = dao.findOne(userId, id);
		if (record == null) {
			throw new BusinessException(ErrorCode.SESSION_NOT_FOUND);
		}
		return record;
	}

	public List<TrainingRecord.Day> calendar(UUID userId, YearMonth month) {
		var from = time.dayRange(month.atDay(1)).from();
		var to = time.dayRange(month.plusMonths(1).atDay(1)).from();
		return dao.summarize(userId, from, to);
```
