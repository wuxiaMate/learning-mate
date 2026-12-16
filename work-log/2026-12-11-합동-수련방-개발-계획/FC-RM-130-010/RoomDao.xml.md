# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

서버가 현재 입장에 저장된 영상 동의와 활성 멤버·사용자를 검사한다.

```xml
<mapper namespace="com.wuxiamate.room.RoomDao">
    <select id="findSocketSeat" resultType="com.wuxiamate.room.RoomDao$SocketSeat">
        SELECT m.id AS member_id,
               m.display_mode = 'CAMERA' AND p.video_consented_at IS NOT NULL AS camera_allowed
        FROM room_participations p
        JOIN room_members m ON m.id = p.member_id AND m.active_room_id = p.room_id AND m.user_id = p.user_id
        JOIN study_rooms r ON r.id = p.room_id AND r.status = 'OPEN'
        JOIN users u ON u.id = p.user_id AND u.status = 'ACTIVE'
        WHERE p.id = #{participationId} AND p.room_id = #{roomId} AND p.present_user_id = #{userId}
    </select>
    <!-- ... 기존 SQL 생략 -->
</mapper>
```
