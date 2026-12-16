# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

고정된 30일 경계에서 오래된 후보가 제외되고 오프라인 상태의 최근 멤버에게 위임되는지 확인한다. 정확히 30일인 방장과 후보가 없는 방장은 유지한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
    @Test
    void delegatesInactiveHostToRecentMemberIncludingOfflineSeats() throws Exception {
        // ... 현재 접속과 마지막 입장 시각 준비 생략
        testClock.set(Instant.parse("2000-01-01T18:40:00Z").plus(30, ChronoUnit.DAYS));
        roomInactiveHostJob.delegate();
        assertThat(get("/api/rooms/" + transferable + "/entry", guest, 200).path("data")
                .path("owned").asBoolean()).isTrue();
        // ... 30일 경계 및 INACTIVE 활동 검사 생략
    }
}
```
