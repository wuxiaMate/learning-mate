# TrainingRecordDao.java

[TrainingRecordDao.java](../../../backend/src/main/java/com/wuxiamate/focus/dao/TrainingRecordDao.java)

TrainingRecordDao에서 수련록 서버 상세와 기록 보존을 처리한다.

변경된 구현을 아래에 표시했다.

```java
import com.wuxiamate.focus.dto.response.TrainingRecord;

@Mapper
public interface TrainingRecordDao {
	TrainingRecord findOne(@Param("userId") UUID userId, @Param("id") UUID id);

	List<TrainingRecord.Segment> findSegments(@Param("id") UUID id);

	List<TrainingRecord.Event> findEvents(@Param("id") UUID id);

	List<TrainingRecord.Day> summarize(@Param("userId") UUID userId, @Param("from") Instant from,
			@Param("to") Instant to);

	List<TrainingRecord> findOnDate(@Param("userId") UUID userId, @Param("from") Instant from,
```
