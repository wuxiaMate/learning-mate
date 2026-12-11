# FocusSegmentDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/FocusSegmentDao.xml)

기존 focus_segments 테이블에서 세션 구간만 교체한다.

```xml
<!-- 수정 또는 추가 -->
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.wuxiamate.focus.dao.FocusSegmentDao">
	<delete id="deleteBySessionId">
		DELETE FROM focus_segments WHERE session_id = #{sessionId}
	</delete>

	<insert id="insertAll">
		INSERT INTO focus_segments (id, session_id, seq, state, reason, started_at, ended_at, seconds)
		VALUES
		<foreach collection="rows" item="row" separator=",">
			(#{row.id}, #{sessionId}, #{row.seq}, #{row.segment.state}, #{row.segment.reason,jdbcType=VARCHAR},
			#{row.segment.startedAt}, #{row.segment.endedAt}, #{row.segment.seconds})
		</foreach>
	</insert>
</mapper>
```
