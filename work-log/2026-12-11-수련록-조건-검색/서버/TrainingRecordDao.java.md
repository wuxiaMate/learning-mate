# TrainingRecordDao.java

[TrainingRecordDao.java](../../../backend/src/main/java/com/wuxiamate/focus/dao/TrainingRecordDao.java)

TrainingRecordDao에서 수련록 조건 검색을 처리한다.

변경된 구현을 아래에 표시했다.

```java

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.dto.request.TrainingRecordSearch;
import com.wuxiamate.focus.dto.response.TrainingRecord;

@Mapper
public interface TrainingRecordDao {
```

```java

	List<TrainingRecord.Day> summarize(@Param("userId") UUID userId, @Param("from") Instant from,
			@Param("to") Instant to);

	List<TrainingRecord.Day> searchDates(@Param("userId") UUID userId, @Param("from") Instant from,
			@Param("to") Instant to, @Param("criteria") TrainingRecordSearch criteria,
			@Param("oldestFirst") boolean oldestFirst, @Param("size") int size, @Param("offset") int offset);

	long countSearchDates(@Param("userId") UUID userId, @Param("from") Instant from, @Param("to") Instant to,
			@Param("criteria") TrainingRecordSearch criteria);

	List<TrainingRecord> searchOnDate(@Param("userId") UUID userId, @Param("from") Instant from,
			@Param("to") Instant to, @Param("criteria") TrainingRecordSearch criteria);

	List<TrainingRecord> findOnDate(@Param("userId") UUID userId, @Param("from") Instant from,
			@Param("to") Instant to);
}
```
