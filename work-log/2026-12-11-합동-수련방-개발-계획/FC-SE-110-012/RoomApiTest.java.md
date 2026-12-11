# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

탈퇴 시 여러 방 정리, 서버 소켓 종료, 방장 위임, 동시 탈퇴, 계정 삭제 후 공지·답변·활동 보존을 실제 MySQL에서 검증한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
    @Test
    void withdrawalEndsAllMembershipsAndPurgeKeepsSharedRoomRecords() throws Exception {
        // ... 로그인, 세 방 입장과 웹소켓 준비 생략
        assertThat(send("DELETE", actor, "/api/users/me", "").statusCode()).isEqualTo(204);
        get("/api/rooms", actor, 401);
        // ... 방장 위임과 멤버십 종료 검사 생략
        assertThat(accountPurgeService.purgeWithdrawn(leaving.getId(),
                testClock.instant().truncatedTo(ChronoUnit.MICROS))).isTrue();
        // ... 보존된 공지와 답변, 익명 작성자 검사 생략
    }
}
```
