# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

방 행 잠금 뒤 현재 멤버 수를 조회하고 입장 정보를 해당 멤버에 저장한다.

```xml
<mapper namespace="com.wuxiamate.room.RoomDao">
    <!-- ... 기존 구현 생략 -->
    <select id="lockRoom" resultType="com.wuxiamate.room.RoomDao$RoomRow">
        <include refid="roomById"/>
        FOR UPDATE
    </select>
    <insert id="insertParticipation">
        <!-- 추가 -->
        INSERT INTO room_participations (id, room_id, user_id, member_id, video_consented_at, joined_at)
        VALUES (#{id}, #{roomId}, #{userId}, #{memberId}, #{consentedAt}, #{now})
    </insert>
</mapper>
```
