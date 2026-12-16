# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

남아 있는 활성 멤버 중 무작위로 후임자를 고른다. 삭제할 입장 이력과 멤버십은 대상 계정으로 한정한다.

```xml
<select id="pickWithdrawalSuccessor" resultType="com.wuxiamate.room.RoomDao$WithdrawalSuccessor">
    SELECT m.id, m.user_id
    FROM room_members m
    JOIN users u ON u.id = m.user_id AND u.status = 'ACTIVE'
    WHERE m.active_room_id = #{roomId}
    ORDER BY RAND()
    LIMIT 1 FOR UPDATE OF m
</select>
```
