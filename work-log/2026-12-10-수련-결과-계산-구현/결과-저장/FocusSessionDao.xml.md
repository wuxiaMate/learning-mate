# FocusSessionDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/FocusSessionDao.xml)

원본 이벤트와 세션 상태를 유지하며 파생 합계·계산 버전·계산 시각을 갱신한다.

```xml
<!-- 수정 또는 추가 -->
<mapper namespace="com.wuxiamate.focus.dao.FocusSessionDao">

<!-- ... 기존 구현 생략 -->

	<update id="updateCalculation">
		UPDATE focus_sessions
		SET focus_seconds = #{result.focusSeconds}, away_seconds = #{result.awaySeconds},
			unknown_seconds = #{result.unknownSeconds}, paused_seconds = #{result.pausedSeconds},
			away_count = #{result.awayCount}, calc_version = #{calcVersion},
			calculated_at = #{calculatedAt}, updated_at = #{calculatedAt}
		WHERE id = #{sessionId}
	</update>
```
