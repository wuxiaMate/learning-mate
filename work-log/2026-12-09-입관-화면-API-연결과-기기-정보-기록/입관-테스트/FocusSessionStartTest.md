# FocusSessionStartTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/focus/FocusSessionStartTest.java)

## 역할과 변경 내용

재시도 응답의 세션 정보와 MySQL에 저장한 기기 종류·앱 버전을 확인한다.

## 핵심 코드

```java
// 수정 또는 추가
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// ... 기존 구현 생략

@SpringBootTest
@ActiveProfiles({"local", "test"})
class FocusSessionStartTest {

// ... 기존 구현 생략

	@Test
	void 요청을_재시도하면_같은_세션과_시작_시각을_돌려준다() {
		var request = request(UUID.randomUUID(), UUID.randomUUID());
		var created = focusSessionService.start(userId, request);
		var replayed = focusSessionService.start(userId, request);

		assertThat(created.created()).isTrue();
		assertThat(replayed.created()).isFalse();
		assertThat(replayed.session().getId()).isEqualTo(created.session().getId());
		assertThat(replayed.session().getStartedAt()).isEqualTo(created.session().getStartedAt());
		assertThat(replayed.session().getRoundNo()).isEqualTo(1);
		assertThat(replayed.session().getClientPlatform()).isEqualTo("PC_WEB");
		assertThat(replayed.session().getClientAppVersion()).isEqualTo("test-build");
		assertThat(jdbc.queryForMap("SELECT client_platform, client_app_version FROM focus_sessions WHERE id = ?",
				created.session().getId().toString()))
				.containsEntry("client_platform", "PC_WEB")
				.containsEntry("client_app_version", "test-build");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM session_events WHERE session_id = ? AND type = 'START'",
				Integer.class, created.session().getId().toString())).isEqualTo(1);
		assertThatThrownBy(() -> focusSessionService.start(userId, request(request.clientKey(), UUID.randomUUID())))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.code()).isEqualTo(ErrorCode.SESSION_ALREADY_ACTIVE));
	}
```
