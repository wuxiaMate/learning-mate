# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

같은 입장 유지, 영물 전환 시 동의 해제, 이전 버전 거부와 다른 멤버가 본 자리 변경을 검증한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
  @Test
  void seatSettingsKeepTheEntryAndRevokeCameraWhenMovingToAPet() throws Exception {
    // ... 방과 영상 입장 준비 생략
    var result = write("PATCH", guestCookie, seat, settings, 200).path("data");
    assertThat(result.path("participationId").asText()).isEqualTo(participationId); // 추가
    // ... 카메라 동의 해제와 상대 화면 검증 생략
  }
}
```
