# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

열린 방만 최신순으로 읽고 활성 멤버와 방 안에서 집중 중인 수련을 집계한다.

```xml
<mapper namespace="com.wuxiamate.room.RoomDao">
    <!-- 추가 -->
    <select id="list" resultType="com.wuxiamate.room.RoomSummary">
        <!-- ... 집계 열 생략 -->
        FROM study_rooms r
        WHERE r.status = 'OPEN'
        <if test="category != null">
            AND r.category = #{category}
        </if>
        ORDER BY r.created_at DESC, r.id DESC
    </select>
</mapper>
```
