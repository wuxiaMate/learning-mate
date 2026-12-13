# TrainingRecordDao.xml · FC-RC-120-005

[원본](../../../backend/src/main/resources/mapper/TrainingRecordDao.xml) · [작업 기록](../README.md)

소유자와 종료 상태를 확인하며 요청에 있는 메모만 갱신한다. 수련록 메모 작성·변경·삭제 지원에 사용한다.

## 핵심 구현

```xml
<!-- … 기존 구현 생략 -->
<mapper namespace="com.wuxiamate.focus.dao.TrainingRecordDao">
	<sql id="columns">
		f.id, f.round_no, f.title, f.kind, f.subject_id, s.name AS subject_name, f.exam_id, e.name AS exam_name,
		f.started_at, f.ended_at, f.target_seconds, f.focus_seconds, f.focus_rate,
		COALESCE(f.away_seconds, 0) AS away_seconds, COALESCE(f.unknown_seconds, 0) AS unknown_seconds,
<!-- 수정 · 소유자와 종료 상태를 확인하며 요청에 있는 메모만 갱신한다 -->
		COALESCE(f.paused_seconds, 0) AS paused_seconds, f.end_reason, r.amount AS reward, r.penalized, f.note
	</sql>

	<sql id="ownedEnded">
		f.user_id = #{userId} AND f.status = 'ENDED'
	</sql>
<!-- … 기존 구현 생략 -->
	</select>

	<update id="edit">
		UPDATE focus_sessions f
		SET <if test="request.note != null">note = NULLIF(#{request.note}, ''),</if>
			title = TRIM(#{request.title}), subject_id = #{request.subjectId,jdbcType=CHAR},
			exam_id = #{request.examId,jdbcType=CHAR}, updated_at = #{now}, version = version + 1
		WHERE <include refid="ownedEnded"/> AND f.id = #{id}
	</update>

	<select id="findSegments" resultType="com.wuxiamate.focus.dto.response.TrainingRecord$Segment">
```
