# TrainingRecordService.java

[TrainingRecordService.java](../../../backend/src/main/java/com/wuxiamate/focus/service/TrainingRecordService.java)

TrainingRecordService에서 수련록 조건 검색을 처리한다.

변경된 구현을 아래에 표시했다.

```java
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.dao.TrainingRecordDao;
import com.wuxiamate.focus.dto.request.TrainingRecordSearch;
import com.wuxiamate.focus.dto.response.TrainingRecord;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
```

```java
		var to = time.dayRange(month.plusMonths(1).atDay(1)).from();
		return dao.summarize(userId, from, to);
	}

	public TrainingRecord.Dates searchDates(UUID userId, TrainingRecordSearch criteria) {
		int firstMonth = criteria.month() == null ? 1 : criteria.month();
		LocalDate start = LocalDate.of(criteria.year(), firstMonth, 1);
		boolean entireYear = criteria.month() == null;
		LocalDate end = entireYear ? start.plusYears(1) : start.plusMonths(1);
		var from = time.dayRange(start).from();
		var to = time.dayRange(end).from();
		int size = entireYear ? 10 : start.lengthOfMonth();
		int page = entireYear && criteria.page() != null ? criteria.page() : 0;
		var days = dao.searchDates(userId, from, to, criteria, entireYear && criteria.oldestFirst(),
				size, page * size);
		long total = entireYear ? dao.countSearchDates(userId, from, to, criteria) : days.size();
		return new TrainingRecord.Dates(days, total, page, size);
	}

	public List<TrainingRecord> searchOnDate(UUID userId, LocalDate date, TrainingRecordSearch criteria) {
		if (date.getYear() != criteria.year()
				|| criteria.month() != null && date.getMonthValue() != criteria.month()) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		var range = time.dayRange(date);
		return dao.searchOnDate(userId, range.from(), range.to(), criteria);
	}

	public List<TrainingRecord> onDate(UUID userId, LocalDate date) {
		var range = time.dayRange(date);
		return dao.findOnDate(userId, range.from(), range.to());
	}
```
