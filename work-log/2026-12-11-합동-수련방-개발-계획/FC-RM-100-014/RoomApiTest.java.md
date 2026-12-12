# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

실제 MySQL과 로그인 세션으로 목록 인증, 분류 필터, 인원 및 수련 중 집계, 비밀번호 응답을 검증한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
	@Test
	void listRequiresLoginAndFiltersCategories() throws Exception { // 추가
		get("/api/rooms", null, 401);
		String cookie = cookie(user());
		var response = get("/api/rooms?category=CODING", cookie, 200);
		assertThat(response.path("data").path("rooms").isArray()).isTrue();
		assertThat(response.path("data").path("totalCount").asInt(-1)).isZero();
		get("/api/rooms?category=WRONG", cookie, 400);
	}
	// ... 집계 검증 생략
}
```
