# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

일반 멤버 거절, 글자 수 제한, 고정 상태 변경, 오래된 버전, 숨김 삭제, 등록 활동을 실제 MySQL로 확인한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
    @Test
    void hostManagesNoticesAndRecordsPosts() throws Exception {
        // ... 방과 멤버 준비 생략
        assertThat(get(room + "/activities", guest, 200).path("data").path("items"))
                .anySatisfy(item -> assertThat(item.path("type").asText()).isEqualTo("NOTICE_POSTED"));
        write("PATCH", host, notice, pin, 409);
        // ... 고정 해제 및 삭제 검사 생략
    }
}
```
