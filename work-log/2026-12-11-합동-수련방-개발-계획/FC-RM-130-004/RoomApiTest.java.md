# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

권한 없는 조회를 차단하고, 한국 자정 전에 시작해 자정 후 종료한 세션의 당일 순공만 반영되는지 검증한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
	@Test
	void snapshotRequiresPresenceAndClipsFocusAtKoreanMidnight() throws Exception {
		// ... 실제 방·멤버와 고정 시계 준비 생략
		var data = get(path, hostCookie, 200).path("data");
		assertThat(data.path("pinnedNotice").asText()).isEqualTo("고정 공지");
		assertThat(data.path("achievedCount").asInt()).isEqualTo(1);
		var seat = data.path("seats").get(0);
		assertThat(seat.path("todaySeconds").asLong()).isEqualTo(7200); // 추가
		assertThat(seat.path("state").asText()).isEqualTo("STUDYING");
		// ... 정리 생략
	}
}
```
