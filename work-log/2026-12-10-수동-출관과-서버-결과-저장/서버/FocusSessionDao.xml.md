# FocusSessionDao.xml

종료 결과 필드를 조회하고 세션 상태와 종료 정보를 갱신해요. [원본 파일](../../../backend/src/main/resources/mapper/FocusSessionDao.xml)

```xml
<!-- 추가 또는 수정 -->
<mapper namespace="com.wuxiamate.focus.dao.FocusSessionDao">
	<resultMap id="focusSession" type="com.wuxiamate.focus.dto.FocusSession">
<!-- … 기존 구현 생략 -->

<!-- 추가 또는 수정 -->
		<result column="focus_seconds" property="focusSeconds"/>
		<result column="away_seconds" property="awaySeconds"/>
		<result column="unknown_seconds" property="unknownSeconds"/>
		<result column="paused_seconds" property="pausedSeconds"/>
		<result column="away_count" property="awayCount"/>
<!-- … 기존 구현 생략 -->

<!-- 추가 또는 수정 -->
	<select id="findOwnedForUpdate" resultMap="focusSession">
		SELECT <include refid="columns"/>, <include refid="outcomeColumns"/>
		FROM focus_sessions
		WHERE id = #{sessionId} AND user_id = #{userId}
		FOR UPDATE
	</select>

	<update id="updateEventState">
<!-- … 기존 구현 생략 -->

<!-- 추가 또는 수정 -->
	<update id="markEnded">
		UPDATE focus_sessions
		SET status = #{status}, ended_at = #{endedAt}, end_reason = #{endReason},
			updated_at = #{updatedAt}, version = version + 1
		WHERE id = #{sessionId}
	</update>
<!-- … 기존 구현 생략 -->
```
