# TrainingRecordDao.java

[TrainingRecordDao.java](../../../backend/src/main/java/com/wuxiamate/focus/dao/TrainingRecordDao.java)

TrainingRecordDao에서 수련록 기록 수정을 처리한다.

변경된 구현을 아래에 표시했다.

```java

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.dto.request.EditTrainingRecordRequest;
import com.wuxiamate.focus.dto.request.TrainingRecordSearch;
import com.wuxiamate.focus.dto.response.TrainingRecord;

@Mapper
public interface TrainingRecordDao {
	TrainingRecord findOne(@Param("userId") UUID userId, @Param("id") UUID id);

	void edit(@Param("userId") UUID userId, @Param("id") UUID id,
			@Param("request") EditTrainingRecordRequest request, @Param("now") Instant now);

	List<TrainingRecord.Segment> findSegments(@Param("id") UUID id);

	List<TrainingRecord.Event> findEvents(@Param("id") UUID id);

```
