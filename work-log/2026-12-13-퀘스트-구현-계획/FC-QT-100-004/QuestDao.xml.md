# QuestDao.xml · FC-QT-100-004

[원본](../../../backend/src/main/resources/mapper/QuestDao.xml) · [작업 기록](../README.md)

사용자·종료 기간·순공 하한으로 제한하고 방 입장은 따로 센다. 종료일 기준 주간·일일 진행 지표 23개 계산에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```xml
<!-- 추가 · 사용자·종료 기간·순공 하한으로 제한하고 방 입장은 따로 센다 -->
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
</mapper>
```
