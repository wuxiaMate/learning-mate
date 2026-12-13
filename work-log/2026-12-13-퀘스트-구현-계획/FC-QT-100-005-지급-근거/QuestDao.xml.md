# QuestDao.xml · FC-QT-100-005-지급-근거

[원본](../../../backend/src/main/resources/mapper/QuestDao.xml) · [작업 기록](../README.md)

지표명과 두 정수를 JSON으로 보존한다. 지급 지표 보존과 성장 저장 실패 롤백 검증에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "https://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.wuxiamate.quest.dao.QuestDao">
	<select id="sessions" resultType="com.wuxiamate.quest.dao.QuestDao$Session">
		SELECT started_at, ended_at, focus_seconds, kind, place_code, subject_id,
		       exam_id IS NOT NULL, note IS NOT NULL AND note REGEXP '[^[:space:]]'
		FROM focus_sessions
		WHERE user_id = #{userId} AND status = 'ENDED' AND focus_seconds >= 1800
		  AND ended_at >= #{from} AND ended_at &lt; #{to}
	</select>

	<select id="entries" resultType="int">
		SELECT COUNT(*) FROM room_participations
		WHERE user_id = #{userId} AND joined_at >= #{from} AND joined_at &lt; #{to}
	</select>

	<select id="claimed" resultType="string">
		SELECT quest_code FROM quest_claims
		WHERE user_id = #{userId} AND period_type = #{period} AND period_start = #{start}
	</select>

	<select id="receipt" resultType="com.wuxiamate.quest.dao.QuestDao$Receipt">
		SELECT catalog_version, reward, claimed_at FROM quest_claims
		WHERE user_id = #{userId} AND period_type = #{period} AND period_start = #{start}
		  AND quest_code = #{code}
	</select>

	<insert id="insertClaim">
		INSERT INTO quest_claims (id, user_id, period_type, period_start, quest_code,
			catalog_version, reward, progress, claimed_at)
		VALUES (#{id}, #{userId}, #{period}, #{start}, #{code}, #{version}, #{reward},
<!-- 수정 · 지표명과 두 정수를 JSON으로 보존한다 -->
			JSON_OBJECT('metric', #{metric}, 'goal', #{goal}, 'current', #{value}), #{now})
	</insert>

	<insert id="insertLedger">
		INSERT INTO inner_power_ledger (id, user_id, entry_type, amount, quest_claim_id, created_at)
		VALUES (#{id}, #{userId}, 'QUEST_REWARD', #{reward}, #{claimId}, #{now})
	</insert>
</mapper>
```
