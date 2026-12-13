# TrainingRecordDao.xml

[TrainingRecordDao.xml](../../../backend/src/main/resources/mapper/TrainingRecordDao.xml)

TrainingRecordDao에서 수련록 통합 검증을 처리한다.

변경된 구현을 아래에 표시했다.

```xml
	<sql id="columns">
		f.id, f.round_no, f.title, f.kind, f.subject_id, s.name AS subject_name, f.exam_id, e.name AS exam_name,
		f.started_at, f.ended_at, f.target_seconds, f.focus_seconds, f.focus_rate,
		COALESCE(f.away_seconds, 0) AS away_seconds, COALESCE(f.unknown_seconds, 0) AS unknown_seconds,
		COALESCE(f.paused_seconds, 0) AS paused_seconds, f.end_reason, r.amount AS reward, r.penalized
	</sql>

	<sql id="ownedEnded">
		f.user_id = #{userId} AND f.status = 'ENDED'
```

```xml

	<sql id="links">
		LEFT JOIN subjects s ON s.id = f.subject_id AND s.user_id = f.user_id
		LEFT JOIN exams e ON e.id = f.exam_id AND e.user_id = f.user_id
		LEFT JOIN session_rewards r ON r.session_id = f.id AND r.user_id = f.user_id
	</sql>

	<sql id="day">
		DATE(CONVERT_TZ(f.started_at, '+00:00', '+09:00'))
```
