# FocusSessionDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/FocusSessionDao.xml)

## 역할과 변경 내용

활성 수련은 고유 인덱스의 active_user_id로 조회한다. 자동 종료 결과는 사용자와 세션 UUID, 종료 상태·사유로 제한한다.

## 핵심 코드

```xml
<!-- 수정 또는 추가 -->
<mapper namespace="com.wuxiamate.focus.dao.FocusSessionDao">
	<resultMap id="focusSession" type="com.wuxiamate.focus.dto.FocusSession">
		<id column="id" property="id"/>
		<result column="user_id" property="userId"/>
		<result column="round_no" property="roundNo"/>

<!-- ... 기존 구현 생략 -->

		<result column="last_seen_at" property="lastSeenAt"/>
		<result column="ended_at" property="endedAt"/>
		<result column="focus_seconds" property="focusSeconds"/>
		<result column="end_reason" property="endReason"/>

<!-- ... 기존 구현 생략 -->

	<select id="findActive" resultMap="focusSession">
		SELECT <include refid="columns"/>
		FROM focus_sessions
		WHERE active_user_id = #{userId}
	</select>

	<select id="findAutoEnded" resultMap="focusSession">
		SELECT <include refid="columns"/>, ended_at, focus_seconds, end_reason
		FROM focus_sessions
		WHERE id = #{sessionId} AND user_id = #{userId} AND status = 'ENDED'
			AND end_reason IN ('CONNECTION_LOST', 'PAUSE_TIMEOUT')
	</select>
```
