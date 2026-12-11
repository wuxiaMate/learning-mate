# FocusSessionDao.xml

출관 결과에서 계획 이동 건수를 쓰고 읽는다. [원본 파일](../../../backend/src/main/resources/mapper/FocusSessionDao.xml)

```xml
<mapper namespace="com.wuxiamate.focus.dao.FocusSessionDao">

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
		<result column="away_seconds" property="awaySeconds"/>
		<result column="unknown_seconds" property="unknownSeconds"/>
		<result column="paused_seconds" property="pausedSeconds"/>
		<result column="away_count" property="awayCount"/>
		<result column="pushed_plan_count" property="pushedPlanCount"/>
		<result column="end_reason" property="endReason"/>
		<result column="created_at" property="createdAt"/>
		<result column="updated_at" property="updatedAt"/>
	</resultMap>

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
		created_at, updated_at
	</sql>

	<sql id="outcomeColumns">
		ended_at, end_reason, focus_seconds, away_seconds, unknown_seconds, paused_seconds, away_count, pushed_plan_count
	</sql>

	<resultMap id="autoEndCandidate" type="com.wuxiamate.focus.dao.FocusSessionDao$AutoEndCandidate">
		<constructor>

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
	</update>

	<update id="markEnded">
		UPDATE focus_sessions
		SET status = #{status}, ended_at = #{endedAt}, end_reason = #{endReason}, pushed_plan_count = #{pushedPlanCount},
			updated_at = #{updatedAt}, version = version + 1
		WHERE id = #{sessionId}
	</update>
```
