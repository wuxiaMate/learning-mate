# TrainingRecordDao.xml

[TrainingRecordDao.xml](../../../backend/src/main/resources/mapper/TrainingRecordDao.xml)

TrainingRecordDao에서 수련록 조건 검색을 처리한다.

변경된 구현을 아래에 표시했다.

```xml
		GROUP BY date
		ORDER BY date
	</select>

	<sql id="searchFilters">
		<if test="criteria.subjectId != null">AND f.subject_id = #{criteria.subjectId}</if>
		<if test="criteria.withoutSubject">AND f.subject_id IS NULL</if>
		<if test="criteria.examId != null">AND f.exam_id = #{criteria.examId}</if>
		<if test="criteria.kind != null">AND f.kind = #{criteria.kind}</if>
		<if test="criteria.title != null and !criteria.title.isBlank()">
			AND LOCATE(LOWER(TRIM(#{criteria.title})), LOWER(f.title)) &gt; 0
		</if>
	</sql>

	<select id="searchDates" resultType="com.wuxiamate.focus.dto.response.TrainingRecord$Day">
		SELECT <include refid="day"/> AS date, COUNT(*) AS session_count, SUM(f.focus_seconds) AS focus_seconds
		FROM focus_sessions f
		WHERE <include refid="ownedEnded"/> AND <include refid="dateRange"/> <include refid="searchFilters"/>
		GROUP BY date
		ORDER BY date <choose><when test="oldestFirst">ASC</when><otherwise>DESC</otherwise></choose>
		LIMIT #{size} OFFSET #{offset}
	</select>

	<select id="countSearchDates" resultType="long">
		SELECT COUNT(DISTINCT <include refid="day"/>)
		FROM focus_sessions f
		WHERE <include refid="ownedEnded"/> AND <include refid="dateRange"/> <include refid="searchFilters"/>
	</select>

	<select id="searchOnDate" resultType="com.wuxiamate.focus.dto.response.TrainingRecord">
		SELECT <include refid="columns"/>
		FROM focus_sessions f <include refid="links"/>
		WHERE <include refid="ownedEnded"/> AND <include refid="dateRange"/> <include refid="searchFilters"/>
		ORDER BY f.started_at, f.id
	</select>

	<select id="findOnDate" resultType="com.wuxiamate.focus.dto.response.TrainingRecord">
		SELECT <include refid="columns"/>
		FROM focus_sessions f <include refid="links"/>
		WHERE <include refid="ownedEnded"/> AND <include refid="dateRange"/>
```
