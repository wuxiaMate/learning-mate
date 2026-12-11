# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

활성 멤버 전체의 종료 세션에서 한국 자정 경계와 겹치는 집중 구간을 합산하고, 현재 수련 상태와 접속을 결합한다.

```xml
<mapper namespace="com.wuxiamate.room.RoomDao">
    <!-- ... 방과 자리 집계 생략 -->
    <select id="findPinnedNotice" resultType="string">
        <!-- 추가 · 숨김 처리하지 않은 최신 고정 공지 -->
        SELECT body FROM room_notices
        WHERE room_id = #{roomId} AND pinned = TRUE AND deleted_at IS NULL
        ORDER BY created_at DESC, id DESC
        LIMIT 1
    </select>
</mapper>
```
