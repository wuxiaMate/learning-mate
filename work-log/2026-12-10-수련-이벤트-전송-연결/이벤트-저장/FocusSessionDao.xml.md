# FocusSessionDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/FocusSessionDao.xml)

MySQL에서 소유자와 세션 UUID로 행을 잠그고 이벤트에 따른 상태와 시각을 함께 갱신한다.

```xml
<!-- 수정 -->
<mapper namespace="com.wuxiamate.focus.dao.FocusSessionDao">

<!-- ... 기존 구현 생략 -->

	<select id="findOwnedForUpdate" resultMap="focusSession">
		SELECT <include refid="columns"/>
		FROM focus_sessions
		WHERE id = #{sessionId} AND user_id = #{userId}
		FOR UPDATE
	</select>

	<update id="updateEventState">
		UPDATE focus_sessions
		SET current_state = #{state}, state_changed_at = #{stateChangedAt},
			last_seen_at = #{lastSeenAt}, updated_at = #{lastSeenAt}
		WHERE id = #{sessionId}
	</update>
```
