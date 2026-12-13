# TrainingRecordService.java

[TrainingRecordService.java](../../../backend/src/main/java/com/wuxiamate/focus/service/TrainingRecordService.java)

TrainingRecordService에서 수련록 월간 달력을 처리한다.

변경된 구현을 아래에 표시했다.

```java
package com.wuxiamate.focus.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.dao.TrainingRecordDao;
import com.wuxiamate.focus.dto.response.TrainingRecord;
import com.wuxiamate.global.time.AppTime;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TrainingRecordService {
	private final TrainingRecordDao dao;
	private final AppTime time;

	public List<TrainingRecord.Day> calendar(UUID userId, YearMonth month) {
		var from = time.dayRange(month.atDay(1)).from();
		var to = time.dayRange(month.plusMonths(1).atDay(1)).from();
		return dao.summarize(userId, from, to);
	}

	public List<TrainingRecord> onDate(UUID userId, LocalDate date) {
		var range = time.dayRange(date);
		return dao.findOnDate(userId, range.from(), range.to());
	}
}
```
