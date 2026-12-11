# PlanDao.xml

보존 대상 확인, 연쇄 이동·반복 분리, 다음 미수련 계획 조회를 지원한다. [원본 파일](../../../backend/src/main/resources/mapper/PlanDao.xml)

```xml
<mapper namespace="com.wuxiamate.plan.dao.PlanDao">

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
			AND p.starts_at &lt; #{to} AND p.ends_at &gt; #{from}
		ORDER BY p.starts_at, p.id
	</select>

	<select id="findNextUntrained" resultMap="plan">
		<include refid="selectPlan"/>
		WHERE p.user_id = #{userId} AND p.deleted_at IS NULL AND p.starts_at &gt;= #{after}
			AND NOT EXISTS (SELECT 1 FROM focus_sessions f
				WHERE f.plan_id = p.id AND f.user_id = p.user_id AND f.status IN ('ACTIVE', 'ENDED'))
		ORDER BY p.starts_at, p.id LIMIT 1
	</select>

	<select id="findEndingAfter" resultMap="plan">
		<include refid="selectPlan"/>
		WHERE p.user_id = #{userId} AND p.deleted_at IS NULL AND p.ends_at &gt; #{from}
		ORDER BY p.starts_at, p.id
	</select>

	<update id="shiftAfterTraining">
		UPDATE plans
		SET starts_at = #{startsAt}, ends_at = #{endsAt}, pushed_by_session_id = #{sessionId},
			detached = (series_id IS NOT NULL), updated_at = #{now}, version = version + 1
		WHERE id = #{id} AND user_id = #{userId} AND deleted_at IS NULL
	</update>

	<select id="findOccurrences" resultMap="plan">
		<include refid="selectPlan"/>
		WHERE p.user_id = #{userId} AND p.series_id = #{seriesId} AND p.occurrence_date &gt;= #{from}
	</select>
```
