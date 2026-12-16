# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

두 계정의 접속 종료, 같은 멤버 ID 재입장, 방을 그만뒀을 때 비밀번호 재요구와 마지막 멤버의 방 닫힘을 실제 MySQL에서 검증한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
	@Test
	void exitKeepsMembershipWhileQuitFreesSeatAndClosesEmptyRoom() throws Exception {
		// ... 방과 두 계정의 입장 생략
		assertThat(send("DELETE", hostCookie, path + "/participations/me", "").statusCode()).isEqualTo(204);
		var afterExit = get(path + "/entry", hostCookie, 200).path("data");
		assertThat(afterExit.path("room").path("memberCount").asInt()).isEqualTo(2); // 추가
		// ... 같은 멤버 ID 재입장, 권한, 닫힘 검증 생략
	}
}
```
