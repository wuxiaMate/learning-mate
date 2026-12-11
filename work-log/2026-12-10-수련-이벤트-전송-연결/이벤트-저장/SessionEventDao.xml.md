# SessionEventDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/SessionEventDao.xml)

마지막 순번과 이미 저장한 이벤트 ID를 조회하고 기존 삽입 경로를 재사용한다.

```xml
<!-- 수정 -->
<mapper namespace="com.wuxiamate.focus.dao.SessionEventDao">

<!-- ... 기존 구현 생략 -->

	<select id="findLatest" resultMap="sessionEvent">
		SELECT <include refid="columns"/>
		FROM session_events
		WHERE session_id = #{sessionId}
		ORDER BY seq DESC LIMIT 1
	</select>

	<select id="findExistingIds" resultType="java.util.UUID">
		SELECT event_id
		FROM session_events
		WHERE session_id = #{sessionId} AND event_id IN
		<foreach collection="eventIds" item="eventId" open="(" separator="," close=")">
			#{eventId}
		</foreach>
	</select>

	<insert id="insert" parameterType="com.wuxiamate.focus.dto.SessionEvent">
		INSERT INTO session_events (<include refid="columns"/>)
		VALUES (
			#{id}, #{sessionId}, #{eventId}, #{seq}, #{type}, #{source}, #{reason,jdbcType=VARCHAR},
			#{occurredAt}, #{createdAt}
		)
	</insert>
</mapper>
```
