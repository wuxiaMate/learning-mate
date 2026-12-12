# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

다른 멤버의 위임 차단, 오래된 버전의 충돌, 방장 변경과 로그 한 건을 실제 MySQL에서 확인한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
	@Test
	void hostCanTransferOnceToAnActiveMember() throws Exception {
		// ... 방과 멤버 두 명 준비 생략
		assertThat(write("PUT", guestCookie, path + "/host", transfer, 403)
				.path("error").path("code").asText()).isEqualTo("ROOM_HOST_REQUIRED");
		// ... 버전 충돌 검증 생략
		write("PUT", hostCookie, path + "/host", transfer, 200); // 추가
		assertThat(get(path, hostCookie, 200).path("data").path("hostNickname").asText())
				.isEqualTo("다음 방장");
		// ... 로그 확인 및 정리 생략
	}
}
```
