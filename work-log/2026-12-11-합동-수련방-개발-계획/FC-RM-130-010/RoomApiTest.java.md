# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

실제 WebSocket 연결에서 다른 참여 ID가 거부되고 영물의 시그널 전달이 차단되며, 동의한 두 브라우저의 연결 정보가 전달되는지 검사한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
    @Test
    void websocketRelaysOnlyBetweenConsentingRoomPeers() throws Exception {
        // ... 방과 로그인 세션 준비 생략
        petSocket.sendText(message, true).join();
        org.assertj.core.api.Assertions.assertThat(pet.next("error").path("code").asText()).isEqualTo("CAMERA_REQUIRED");
        hostSocket.sendText(message, true).join();
        var signal = guest.next("signal");
        assertThat(signal.path("from").asText()).isEqualTo(hostMember); // 추가
        // ... 메시지 데이터와 정리 생략
    }
}
```
