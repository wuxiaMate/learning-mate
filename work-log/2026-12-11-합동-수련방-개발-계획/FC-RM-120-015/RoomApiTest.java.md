# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

실제 로그인과 MySQL에서 비밀번호·동의 검증, 동일 입장 재시도와 마지막 자리 동시 요청을 확인한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
	@Test
	void onlyOneConcurrentRequestGetsTheLastMemberSeat() throws Exception {
		// ... 방·계정과 두 동시 요청 준비 생략
		assertThat(java.util.List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
				.containsExactlyInAnyOrder(200, 409); // 추가
		// ... 인원 검증과 DB 정리 생략
	}
}
```
