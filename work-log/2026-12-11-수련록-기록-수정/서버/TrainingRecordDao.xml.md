# TrainingRecordDao.xml

[TrainingRecordDao.xml](../../../backend/src/main/resources/mapper/TrainingRecordDao.xml)

TrainingRecordDao에서 수련록 기록 수정을 처리한다.

변경된 구현을 아래에 표시했다.

```xml
		FROM focus_sessions f <include refid="links"/>
		WHERE <include refid="ownedEnded"/> AND f.id = #{id}
	</select>

	<update id="edit">
		UPDATE focus_sessions f
		SET title = TRIM(#{request.title}), subject_id = #{request.subjectId,jdbcType=CHAR},
			exam_id = #{request.examId,jdbcType=CHAR}, updated_at = #{now}, version = version + 1
		WHERE <include refid="ownedEnded"/> AND f.id = #{id}
	</update>

	<select id="findSegments" resultType="com.wuxiamate.focus.dto.response.TrainingRecord$Segment">
		SELECT state, started_at, ended_at, seconds
		FROM focus_segments
		WHERE session_id = #{id}
```
