# FocusSessionDao.xml

진행 중이며 1시간을 넘긴 무응답·일시정지 세션만 조회한다. [원본 파일](../../../backend/src/main/resources/mapper/FocusSessionDao.xml)

```xml
<!-- 수정 -->
	<resultMap id="autoEndCandidate" type="com.wuxiamate.focus.dao.FocusSessionDao$AutoEndCandidate">
		<constructor>
			<idArg column="id" javaType="java.util.UUID"/>
			<arg column="user_id" javaType="java.util.UUID"/>
		</constructor>
	</resultMap>

	<select id="findAutoEndCandidates" resultMap="autoEndCandidate">
		SELECT id, user_id
		FROM focus_sessions
		WHERE status = 'ACTIVE'
			AND (last_seen_at &lt; #{cutoff} OR (current_state = 'PAUSED' AND state_changed_at &lt; #{cutoff}))
		<if test="afterId != null">
			AND id &gt; #{afterId}
		</if>
		ORDER BY id
		LIMIT #{limit}
	</select>
```
