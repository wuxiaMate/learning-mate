# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

활성 행만 종료하고 종료 사유와 시각을 기록한다. 열린 방은 닫힘으로 변경하고 버전을 증가시킨다.

```xml
<mapper namespace="com.wuxiamate.room.RoomDao">
    <!-- ... 입장과 멤버 종료 생략 -->
    <update id="closeRoom">
        <!-- 추가 · 닫힌 방을 다시 열지 않음 -->
        UPDATE study_rooms SET status = 'CLOSED', closed_at = #{now}, updated_at = #{now}, version = version + 1
        WHERE id = #{roomId} AND status = 'OPEN'
    </update>
</mapper>
```
