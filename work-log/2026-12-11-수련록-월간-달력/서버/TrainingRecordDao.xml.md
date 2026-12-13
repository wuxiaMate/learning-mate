# TrainingRecordDao.xml

[TrainingRecordDao.xml](../../../backend/src/main/resources/mapper/TrainingRecordDao.xml)

TrainingRecordDao에서 수련록 월간 달력을 처리한다.

변경된 구현을 아래에 표시했다.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "https://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.wuxiamate.focus.dao.TrainingRecordDao">
	<sql id="columns">
		f.id, f.round_no, f.title, f.kind, f.subject_id, s.name AS subject_name, f.exam_id, e.name AS exam_name,
		f.started_at, f.ended_at, f.target_seconds, f.focus_seconds, f.focus_rate,
		COALESCE(f.away_seconds, 0) AS away_seconds, COALESCE(f.unknown_seconds, 0) AS unknown_seconds,
		COALESCE(f.paused_seconds, 0) AS paused_seconds, f.end_reason
	</sql>

	<sql id="ownedEnded">
		f.user_id = #{userId} AND f.status = 'ENDED'
	</sql>

	<sql id="dateRange">
		f.started_at &gt;= #{from} AND f.started_at &lt; #{to}
	</sql>

	<sql id="links">
		LEFT JOIN subjects s ON s.id = f.subject_id AND s.user_id = f.user_id
		LEFT JOIN exams e ON e.id = f.exam_id AND e.user_id = f.user_id
	</sql>

	<sql id="day">
		DATE(CONVERT_TZ(f.started_at, '+00:00', '+09:00'))
	</sql>

	<select id="summarize" resultType="com.wuxiamate.focus.dto.response.TrainingRecord$Day">
		SELECT <include refid="day"/> AS date, COUNT(*) AS session_count, SUM(f.focus_seconds) AS focus_seconds
		FROM focus_sessions f
		WHERE <include refid="ownedEnded"/> AND <include refid="dateRange"/>
		GROUP BY date
		ORDER BY date
	</select>

	<select id="findOnDate" resultType="com.wuxiamate.focus.dto.response.TrainingRecord">
		SELECT <include refid="columns"/>
		FROM focus_sessions f <include refid="links"/>
		WHERE <include refid="ownedEnded"/> AND <include refid="dateRange"/>
		ORDER BY f.started_at, f.id
	</select>
</mapper>
```
