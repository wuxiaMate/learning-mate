# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml) · [전체 변경 기록](../README.md)

매퍼 이름과 결과 타입을 옮긴 자바 클래스에 맞췄다. SQL과 파라미터는 유지했다.

파일 위치는 그대로 유지했다.

```xml
<mapper namespace="com.wuxiamate.room.dao.RoomDao">
    <!-- 수정 — DAO와 분리한 DTO의 전체 경로를 반영 -->
    <!-- ... 기존 SQL 생략 -->
    <select id="list" resultType="com.wuxiamate.room.dto.response.RoomSummary">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="findInvite" resultType="com.wuxiamate.room.dto.response.RoomInvite">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="resolveInvite" resultType="com.wuxiamate.room.dto.response.RoomSummary">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="findCreated" resultType="com.wuxiamate.room.dto.response.RoomSummary">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="findSummary" resultType="com.wuxiamate.room.dto.response.RoomSummary">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="listLiveSessions" resultType="com.wuxiamate.room.dao.RoomDao$LiveSession">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="listSeats" resultType="com.wuxiamate.room.dto.response.RoomSnapshot$Seat">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="listNotices" resultType="com.wuxiamate.room.dao.RoomDao$NoticeRow">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="listNoticeReplies" resultType="com.wuxiamate.room.dto.response.RoomNoticeBoard$Reply">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="findReplyAuthor" resultType="com.wuxiamate.room.dao.RoomDao$ReplyAuthor">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="findSocketSeat" resultType="com.wuxiamate.room.dao.RoomDao$SocketSeat">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="findEntriesOlderThan" resultType="com.wuxiamate.room.dao.RoomDao$EntryRef">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="activityKey" resultType="com.wuxiamate.room.dao.RoomDao$ActivityKey">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="listActivities" resultType="com.wuxiamate.room.dto.response.RoomActivityPage$Item">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="findRoom" resultType="com.wuxiamate.room.dao.RoomDao$RoomRow">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="lockRoom" resultType="com.wuxiamate.room.dao.RoomDao$RoomRow">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="findMember" resultType="com.wuxiamate.room.dto.response.RoomEntry$Member">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="findActiveParticipation" resultType="com.wuxiamate.room.dao.RoomDao$ActiveParticipation">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
    <select id="pickWithdrawalSuccessor" resultType="com.wuxiamate.room.dao.RoomDao$WithdrawalSuccessor">
        <!-- ... 기존 SQL 생략 -->
    </select>
    <!-- ... 기존 SQL 생략 -->
</mapper>
```
