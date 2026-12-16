# UserGrowthDao.xml · FC-YD-100-006

[원본](../../../backend/src/main/resources/mapper/UserGrowthDao.xml) · [작업 기록](../README.md)

내공 원장의 발생 시각으로 합계를 조회한다. 한국 날짜별 지급 원장으로 연무장 오늘 내공 표시에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.wuxiamate.growth.dao.UserGrowthDao">
	<resultMap id="userGrowth" type="com.wuxiamate.growth.dto.UserGrowth">
		<id column="user_id" property="userId"/>
		<result column="inner_power" property="innerPower"/>
		<result column="realm_code" property="realm"/>
		<result column="version" property="version"/>
		<result column="updated_at" property="updatedAt"/>
	</resultMap>

	<sql id="columns">
		user_id, inner_power, realm_code, version, updated_at
	</sql>

	<select id="findById" resultMap="userGrowth">
		SELECT <include refid="columns"/>
		FROM user_growth
		WHERE user_id = #{userId}
	</select>

<!-- 수정 · 내공 원장의 발생 시각으로 합계를 조회한다 -->
	<select id="sumLedger" resultType="long">
		SELECT COALESCE(SUM(amount), 0) FROM inner_power_ledger
		WHERE user_id = #{userId} AND created_at >= #{from} AND created_at &lt; #{to}
	</select>

	<insert id="insert" parameterType="com.wuxiamate.growth.dto.UserGrowth">
		INSERT INTO user_growth (<include refid="columns"/>)
		VALUES (
			#{userId}, #{innerPower}, #{realm}, #{version}, #{updatedAt}
		)
	</insert>

	<update id="updateProgress">
		UPDATE user_growth
		SET inner_power = #{innerPower}, realm_code = #{realm}, version = version + 1, updated_at = #{now}
		WHERE user_id = #{userId} AND version = #{version}
	</update>

	<delete id="deleteAllOfUser">
		DELETE FROM user_growth WHERE user_id = #{userId}
	</delete>
</mapper>
```
