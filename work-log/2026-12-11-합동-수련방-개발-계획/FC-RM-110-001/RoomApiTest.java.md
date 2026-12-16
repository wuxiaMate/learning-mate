# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

실제 MySQL에서 재시도 시 동일한 방 ID, 첫 공지 한 건, 정원 기본값과 비밀번호 해시를 확인한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
	@Test
	void createsRoomWithPinnedNoticeAndSafelyRetries() throws Exception {
		// ... 로그인과 요청 JSON 준비 생략
		var created = postRoom(cookie, body, 201).path("data");
		roomId = created.path("id").asText();
		assertThat(created.path("capacity").asInt()).isEqualTo(12);
		assertThat(postRoom(cookie, body, 201).path("data").path("id").asText()).isEqualTo(roomId); // 추가
		// ... DB 단언과 정리 생략
	}
}
```
