# FocusSessionDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/FocusSessionDao.xml)

## 역할과 변경 내용

MyBatis가 기존 MySQL 컬럼으로 기기 정보를 읽고 저장한다. 선택값을 생략하면 SQL NULL로 저장한다.

## 핵심 코드

```xml
<!-- 수정 또는 추가 -->
<mapper namespace="com.wuxiamate.focus.dao.FocusSessionDao">
	<resultMap id="focusSession" type="com.wuxiamate.focus.dto.FocusSession">
		<id column="id" property="id"/>
		<result column="user_id" property="userId"/>
		<result column="round_no" property="roundNo"/>
		<result column="client_key" property="clientKey"/>
		<result column="kind" property="kind"/>
		<result column="title" property="title"/>
		<result column="target_seconds" property="targetSeconds"/>
		<result column="place_code" property="placeCode"/>
		<result column="client_device_id" property="clientDeviceId"/>
		<result column="client_platform" property="clientPlatform"/>
		<result column="client_app_version" property="clientAppVersion"/>
		<result column="status" property="status"/>
		<result column="current_state" property="currentState"/>
		<result column="started_at" property="startedAt"/>
		<result column="state_changed_at" property="stateChangedAt"/>
		<result column="last_seen_at" property="lastSeenAt"/>
		<result column="created_at" property="createdAt"/>
		<result column="updated_at" property="updatedAt"/>
	</resultMap>

	<sql id="columns">
		id, user_id, round_no, client_key, kind, title, target_seconds, place_code,
		client_device_id, client_platform, client_app_version, status, current_state, started_at, state_changed_at, last_seen_at,
		created_at, updated_at
	</sql>

<!-- ... 기존 구현 생략 -->

<insert id="insert" parameterType="com.wuxiamate.focus.dto.FocusSession">
		INSERT INTO focus_sessions (<include refid="columns"/>)
		VALUES (
			#{id}, #{userId}, #{roundNo}, #{clientKey}, #{kind}, #{title},
			#{targetSeconds,jdbcType=INTEGER}, #{placeCode}, #{clientDeviceId},
			#{clientPlatform,jdbcType=VARCHAR}, #{clientAppVersion,jdbcType=VARCHAR}, #{status},
			#{currentState}, #{startedAt}, #{stateChangedAt}, #{lastSeenAt}, #{createdAt}, #{updatedAt}
		)
	</insert>
```
