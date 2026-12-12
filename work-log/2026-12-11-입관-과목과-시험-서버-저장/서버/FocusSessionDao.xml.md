# FocusSessionDao.xml

[FocusSessionDao.xml](../../../backend/src/main/resources/mapper/FocusSessionDao.xml)

FocusSessionDao에서 입관 과목과 시험 서버 저장을 처리한다.

변경된 구현을 아래에 표시했다.

```xml
		<result column="client_key" property="clientKey"/>
		<result column="kind" property="kind"/>
		<result column="title" property="title"/>
		<result column="plan_id" property="planId"/>
		<result column="subject_id" property="subjectId"/>
		<result column="exam_id" property="examId"/>
		<result column="target_seconds" property="targetSeconds"/>
		<result column="place_code" property="placeCode"/>
		<result column="client_device_id" property="clientDeviceId"/>
		<result column="client_platform" property="clientPlatform"/>
```

```xml
		<result column="updated_at" property="updatedAt"/>
	</resultMap>

	<sql id="columns">
		id, user_id, round_no, client_key, kind, title, plan_id, subject_id, exam_id, target_seconds, place_code,
		client_device_id, client_platform, client_app_version, status, current_state, started_at, state_changed_at, last_seen_at,
		created_at, updated_at
	</sql>

```

```xml
	<insert id="insert" parameterType="com.wuxiamate.focus.dto.FocusSession">
		INSERT INTO focus_sessions (<include refid="columns"/>)
		VALUES (
			#{id}, #{userId}, #{roundNo}, #{clientKey}, #{kind}, #{title}, #{planId,jdbcType=CHAR},
			#{subjectId,jdbcType=CHAR}, #{examId,jdbcType=CHAR},
			#{targetSeconds,jdbcType=INTEGER}, #{placeCode}, #{clientDeviceId},
			#{clientPlatform,jdbcType=VARCHAR}, #{clientAppVersion,jdbcType=VARCHAR}, #{status},
			#{currentState}, #{startedAt}, #{stateChangedAt}, #{lastSeenAt}, #{createdAt}, #{updatedAt}
		)
```
