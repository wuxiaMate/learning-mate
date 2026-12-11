# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

생성 쿼리로 방장 멤버와 선택한 고정 공지를 저장한다. 생성 재요청 조회에 공개 카드의 필드를 재사용한다.

```xml
<mapper namespace="com.wuxiamate.room.RoomDao">
    <!-- ... 방·방장 저장 생략 -->
    <insert id="insertFirstNotice">
        <!-- 추가 -->
        INSERT INTO room_notices (id, room_id, author_member_id, body, pinned, created_at, updated_at)
        VALUES (#{id}, #{roomId}, #{memberId}, #{body}, TRUE, #{now}, #{now})
    </insert>
</mapper>
```
