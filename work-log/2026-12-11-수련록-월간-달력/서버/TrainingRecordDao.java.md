# TrainingRecordDao.java

[TrainingRecordDao.java](../../../backend/src/main/java/com/wuxiamate/focus/dao/TrainingRecordDao.java)

TrainingRecordDao에서 수련록 월간 달력을 처리한다.

변경된 구현을 아래에 표시했다.

```java
package com.wuxiamate.focus.dao;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.dto.response.TrainingRecord;

@Mapper
public interface TrainingRecordDao {
	List<TrainingRecord.Day> summarize(@Param("userId") UUID userId, @Param("from") Instant from,
			@Param("to") Instant to);

	List<TrainingRecord> findOnDate(@Param("userId") UUID userId, @Param("from") Instant from,
			@Param("to") Instant to);
}
```
