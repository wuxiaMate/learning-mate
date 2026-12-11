# UserSettingsDao.xml

서로 다른 수련 종류의 설정을 같은 JSON에 보존하며 버전을 비교한다. [원본 파일](../../../backend/src/main/resources/mapper/UserSettingsDao.xml)

```xml
<mapper namespace="com.wuxiamate.user.dao.UserSettingsDao">

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
		FROM user_settings
		WHERE user_id = #{userId}
	</select>

	<select id="findTrainingSetup" resultType="string">
		SELECT JSON_EXTRACT(training_setup, CONCAT('$.', #{kind}))
		FROM user_settings WHERE user_id = #{userId}
	</select>

	<update id="updateTrainingSetup">
		UPDATE user_settings
		SET training_setup = JSON_SET(training_setup, CONCAT('$.', #{kind}), CAST(#{setup} AS JSON)),
			version = version + 1, updated_at = #{now}
		WHERE user_id = #{userId} AND version = #{version}
	</update>

	<insert id="insert" parameterType="com.wuxiamate.user.dto.UserSettings">
		INSERT INTO user_settings (<include refid="columns"/>)
		VALUES (
			#{userId}, #{version}, #{updatedAt}
```
