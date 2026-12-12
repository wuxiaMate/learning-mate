# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

활성 멤버의 계정 식별자를 찾고 방장을 바꾸며 방의 버전을 올린다.

```xml
<mapper namespace="com.wuxiamate.room.RoomDao">
    <!-- ... 후보 조회 생략 -->
    <update id="updateHost">
        <!-- 추가 -->
        UPDATE study_rooms SET host_id = #{hostId}, updated_at = #{now}, version = version + 1 WHERE id = #{roomId}
    </update>
    <!-- ... 활동 기록 생략 -->
</mapper>
```
