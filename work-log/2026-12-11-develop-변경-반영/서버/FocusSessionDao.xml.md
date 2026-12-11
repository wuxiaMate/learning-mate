# FocusSessionDao.xml

계획과 기기 정보, 보상 계산에 필요한 집중률, 출관 합계 매핑을 보존한다. [원본 파일](../../../backend/src/main/resources/mapper/FocusSessionDao.xml)

```xml
<!-- 수정 -->
<mapper namespace="com.wuxiamate.focus.dao.FocusSessionDao">
<!-- … 기존 구현 생략 -->

<!-- 수정 -->
		<result column="focus_seconds" property="focusSeconds"/>
		<result column="focus_rate" property="focusRate"/>
		<result column="away_seconds" property="awaySeconds"/>
		<result column="unknown_seconds" property="unknownSeconds"/>
		<result column="paused_seconds" property="pausedSeconds"/>
		<result column="away_count" property="awayCount"/>
		<result column="end_reason" property="endReason"/>
		<result column="created_at" property="createdAt"/>
		<result column="updated_at" property="updatedAt"/>
<!-- … 기존 구현 생략 -->

<!-- 수정 -->
	<sql id="columns">
		id, user_id, round_no, client_key, kind, title, plan_id, target_seconds, place_code,
		client_device_id, client_platform, client_app_version, status, current_state, started_at, state_changed_at, last_seen_at,
		created_at, updated_at
	</sql>

	<sql id="outcomeColumns">
		ended_at, end_reason, focus_seconds, away_seconds, unknown_seconds, paused_seconds, away_count
	</sql>
<!-- … 기존 구현 생략 -->

<!-- 수정 -->
	<insert id="insert" parameterType="com.wuxiamate.focus.dto.FocusSession">
		INSERT INTO focus_sessions (<include refid="columns"/>)
		VALUES (
			#{id}, #{userId}, #{roundNo}, #{clientKey}, #{kind}, #{title}, #{planId,jdbcType=CHAR},
			#{targetSeconds,jdbcType=INTEGER}, #{placeCode}, #{clientDeviceId},
			#{clientPlatform,jdbcType=VARCHAR}, #{clientAppVersion,jdbcType=VARCHAR}, #{status},
			#{currentState}, #{startedAt}, #{stateChangedAt}, #{lastSeenAt}, #{createdAt}, #{updatedAt}
		)
	</insert>
<!-- … 기존 구현 생략 -->
```
