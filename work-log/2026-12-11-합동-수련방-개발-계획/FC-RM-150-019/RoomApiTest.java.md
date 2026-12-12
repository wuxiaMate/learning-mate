# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

멤버십·답변 길이·소유권과 숨김 저장을 실제 DB에서 확인한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
    @Test
    void membersReplyAndOnlyAuthorOrHostCanHideReplies() throws Exception {
        // ... 테스트 방과 멤버 구성 생략
        write("DELETE", other, replies + "/" + replyId, "", 403);
        write("DELETE", host, room + "/notices/" + UUID.randomUUID() + "/replies/" + replyId, "", 404);
        assertThat(write("DELETE", author, replies + "/" + replyId, "", 200)
                .path("data").path("notices").get(0).path("replies")).isEmpty();
        // ... 방장 삭제 검증 생략
    }
}
```
