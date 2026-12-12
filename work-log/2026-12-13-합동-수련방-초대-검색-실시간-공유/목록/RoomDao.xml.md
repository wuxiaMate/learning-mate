# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

이름과 소개를 부분 일치로 찾고 카테고리와 함께 적용한다. 접속한 멤버의 현재 수련 이벤트를 일괄 조회하고 숨김 공지를 제외한다.

## 주요 구현

```xml
<!-- 기존 구현 생략 -->
<mapper namespace="com.wuxiamate.room.RoomDao">
<!-- 기존 구현 생략 -->
    <select id="list" resultType="com.wuxiamate.room.RoomSummary">
        <include refid="directoryColumns"/>
        FROM study_rooms r
        WHERE r.status = 'OPEN'
        <if test="category != null">
            AND r.category = #{category}
        </if>
<!-- 수정 -->
        <if test="query != null and query != ''">
            AND (LOCATE(LOWER(#{query}), LOWER(r.name)) > 0 OR LOCATE(LOWER(#{query}), LOWER(r.description)) > 0)
        </if>
        ORDER BY r.created_at DESC, r.id DESC
<!-- 수정 -->
    </select>
    <update id="saveInvite">
        UPDATE study_rooms SET invite_code = #{code}, invite_expires_at = #{expiresAt} WHERE id = #{roomId}
    </update>
    <select id="findInvite" resultType="com.wuxiamate.room.RoomInviteService$Invite">
        SELECT invite_code AS code, invite_expires_at AS expires_at FROM study_rooms
        WHERE id = #{roomId} AND status = 'OPEN' AND invite_expires_at > #{now}
    </select>
    <select id="resolveInvite" resultType="com.wuxiamate.room.RoomSummary">
        <include refid="directoryColumns"/>
        FROM study_rooms r
        WHERE r.status = 'OPEN' AND r.invite_code = #{code} AND r.invite_expires_at > #{now}
    </select>
    <select id="findCreated" resultType="com.wuxiamate.room.RoomSummary">
        <include refid="directoryColumns"/>
        FROM study_rooms r
<!-- 기존 구현 생략 -->
    <select id="findSummary" resultType="com.wuxiamate.room.RoomSummary">
        <include refid="directoryColumns"/>
        FROM study_rooms r
        WHERE r.id = #{roomId} AND r.status = 'OPEN'
    </select>

<!-- 수정 -->
    <sql id="liveStudies">
        FROM room_participations p
        JOIN focus_sessions f ON f.active_user_id = p.present_user_id
    </sql>
    <select id="listLiveSessions" resultType="com.wuxiamate.room.RoomDao$LiveSession">
        SELECT p.member_id, f.id AS session_id, f.last_seen_at
        <include refid="liveStudies"/>
        WHERE p.room_id = #{roomId}
    </select>
    <select id="listLiveEvents" resultMap="com.wuxiamate.focus.dao.SessionEventDao.sessionEvent">
        SELECT e.*
        <include refid="liveStudies"/>
        JOIN session_events e ON e.session_id = f.id
        WHERE p.room_id = #{roomId}
        ORDER BY e.session_id, e.seq
    </select>

    <select id="listSeats" resultType="com.wuxiamate.room.RoomSnapshot$Seat">
        SELECT m.id, m.nickname, m.status_message, m.user_id = r.host_id AS host, m.user_id = #{viewerId} AS me,
               CASE WHEN p.video_consented_at IS NOT NULL THEN m.display_mode ELSE 'PET' END AS display_mode,
               m.pet_look, COALESCE(history.focus_seconds, 0) AS today_seconds,
               CASE
                   WHEN p.id IS NULL THEN 'OFFLINE'
                   WHEN active.current_state = 'FOCUS' THEN 'STUDYING'
<!-- 수정 -->
                   WHEN active.id IS NOT NULL OR history.focus_seconds > 0 THEN 'AWAY'
                   ELSE 'IDLE'
               END AS state,
               m.version
        FROM room_members m
<!-- 기존 구현 생략 -->
            GROUP BY s.user_id
        ) history ON history.user_id = m.user_id
        WHERE m.active_room_id = #{roomId}
        ORDER BY FIELD(state, 'STUDYING', 'AWAY', 'IDLE', 'OFFLINE'), today_seconds DESC, m.id
<!-- 수정 -->
    </select>

    <select id="findLatestNotice" resultType="string">
        SELECT body FROM room_notices WHERE room_id = #{roomId} AND deleted_at IS NULL
        ORDER BY created_at DESC, id DESC LIMIT 1
    </select>

    <select id="findPinnedNotice" resultType="string">
        SELECT body FROM room_notices
<!-- 기존 구현 생략 -->
</mapper>
```
