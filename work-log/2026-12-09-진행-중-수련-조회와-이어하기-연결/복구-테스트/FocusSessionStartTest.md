# FocusSessionStartTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/focus/FocusSessionStartTest.java)

## 역할과 변경 내용

MySQL에서 같은 기기·다른 기기·계정 격리와 저장된 자동 종료 결과를 검증한다.

## 핵심 코드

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
				.map(session -> session.getId()).contains(started.getId());
		assertThat(focusSessionService.active(UUID.randomUUID(), deviceId)).isEmpty();
		assertThatThrownBy(() -> focusSessionService.active(userId, UUID.randomUUID()))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.code()).isEqualTo(ErrorCode.SESSION_ON_OTHER_DEVICE));
	}

	@Test
	void 자동_종료된_결과는_수련_소유자에게만_반환한다() {
		UUID deviceId = UUID.randomUUID();
		var started = focusSessionService.start(userId, request(UUID.randomUUID(), deviceId)).session();
		assertThatThrownBy(() -> focusSessionService.autoEnded(userId, started.getId()))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.code()).isEqualTo(ErrorCode.SESSION_NOT_FOUND));

		jdbc.update("""
				UPDATE focus_sessions
				SET status = 'ENDED', ended_at = started_at, end_reason = 'CONNECTION_LOST',
					focus_seconds = 0, calc_version = 1
				WHERE id = ?
				""", started.getId().toString());

		assertThat(focusSessionService.active(userId, deviceId)).isEmpty();
		var ended = focusSessionService.autoEnded(userId, started.getId());
		assertThat(ended.getEndedAt()).isEqualTo(started.getStartedAt());
		assertThat(ended.getFocusSeconds()).isZero();
		assertThat(ended.getEndReason()).isEqualTo("CONNECTION_LOST");
		assertThatThrownBy(() -> focusSessionService.autoEnded(UUID.randomUUID(), started.getId()))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.code()).isEqualTo(ErrorCode.SESSION_NOT_FOUND));
	}
```
