# TrainingRecordDao.xml

[TrainingRecordDao.xml](../../../backend/src/main/resources/mapper/TrainingRecordDao.xml)

TrainingRecordDao에서 수련록 서버 상세와 기록 보존을 처리한다.

변경된 구현을 아래에 표시했다.

```xml
	<sql id="day">
		DATE(CONVERT_TZ(f.started_at, '+00:00', '+09:00'))
	</sql>

	<select id="findOne" resultType="com.wuxiamate.focus.dto.response.TrainingRecord">
		SELECT <include refid="columns"/>
		FROM focus_sessions f <include refid="links"/>
		WHERE <include refid="ownedEnded"/> AND f.id = #{id}
	</select>

	<select id="findSegments" resultType="com.wuxiamate.focus.dto.response.TrainingRecord$Segment">
		SELECT state, started_at, ended_at, seconds
		FROM focus_segments
		WHERE session_id = #{id}
		ORDER BY seq
	</select>

	<select id="findEvents" resultType="com.wuxiamate.focus.dto.response.TrainingRecord$Event">
		SELECT type, reason, occurred_at
		FROM session_events
		WHERE session_id = #{id}
		ORDER BY occurred_at, seq
	</select>

	<select id="summarize" resultType="com.wuxiamate.focus.dto.response.TrainingRecord$Day">
		SELECT <include refid="day"/> AS date, COUNT(*) AS session_count, SUM(f.focus_seconds) AS focus_seconds
		FROM focus_sessions f
		WHERE <include refid="ownedEnded"/> AND <include refid="dateRange"/>
```
