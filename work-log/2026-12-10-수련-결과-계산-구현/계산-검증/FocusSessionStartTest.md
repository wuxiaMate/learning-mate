# FocusSessionStartTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/focus/FocusSessionStartTest.java)

활성 조회 결과에 계산값이 추가된 뒤에도 원래 세션 UUID와 기기 격리가 유지되는지 확인한다.

```java
// 수정 또는 추가
@SpringBootTest
@ActiveProfiles({"local", "test"})
class FocusSessionStartTest {

// ... 기존 구현 생략

	@Test
	void 활성_수련은_내_계정과_시작한_기기에서만_조회한다() {
		UUID deviceId = UUID.randomUUID();
		assertThat(focusSessionService.active(userId, deviceId)).isEmpty();
		var started = focusSessionService.start(userId, request(UUID.randomUUID(), deviceId)).session();

		assertThat(focusSessionService.active(userId, deviceId))
				.map(result -> result.session().getId()).contains(started.getId());
		assertThat(focusSessionService.active(UUID.randomUUID(), deviceId)).isEmpty();
		assertThatThrownBy(() -> focusSessionService.active(userId, UUID.randomUUID()))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.code()).isEqualTo(ErrorCode.SESSION_ON_OTHER_DEVICE));
	}
```
