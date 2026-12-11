# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

고정 시각으로 잡을 실행해서 90일 경계의 1마이크로초 전·일치·후를 구분한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
    @Test
    void activityCleanupKeepsExactlyNinetyDayOldLog() throws Exception {
        // ... 경계 전·일치·후의 로그를 저장하는 부분 생략
        testClock.set(cutoff.plus(90, ChronoUnit.DAYS));
        roomActivityCleanup.deleteExpired();
        assertThat(jdbcTemplate.queryForList("""
                SELECT type FROM room_activity_logs WHERE room_id = ? AND type IN ('JOINED', 'LEFT', 'SHARE_ON')
                ORDER BY created_at
                """, String.class, id)).containsExactly("LEFT", "SHARE_ON");
        // ... 테스트 데이터 정리 생략
    }
}
```
