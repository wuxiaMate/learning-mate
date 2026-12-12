# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

MySQL 기반 테스트에서 멤버 권한과 숨김 필터, 정렬 순서를 검증한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
    @Test
    void noticeBoardReturnsRoomDetailsAndVisibleNoticesToMembers() throws Exception {
        // ... 방과 테스트 데이터 준비 생략
        get(room + "/notices", guest, 404);
        // ... 멤버 가입과 테스트 데이터 준비 생략
        var memberBoard = get(room + "/notices", guest, 200).path("data");
        var notices = memberBoard.path("notices");
        assertThat(notices).extracting(item -> item.path("text").asText())
                .containsExactly("고정 공지", "일반 공지");
        assertThat(notices.get(0).path("replies")).extracting(item -> item.path("text").asText())
                .containsExactly("첫째", "둘째");
    }
}
```
