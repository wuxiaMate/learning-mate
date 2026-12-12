# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

다른 방 멤버의 접근을 거부하고 방 닉네임과 다음 페이지를 검증한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
  @Test
  void activityHistoryUsesRoomNamesAndPaginatesWithoutExposingOtherRooms() throws Exception {
    // ... 방과 입장 설정 생략
    assertThat(newest.path("nickname").asText()).isEqualTo("방안이름");
    assertThat(newest.has("userId")).isFalse(); // 추가
    // ... 다음 페이지 검증 생략
  }
}
```
