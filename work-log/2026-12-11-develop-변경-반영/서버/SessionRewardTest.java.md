# SessionRewardTest.java

보상 검증용 입관 요청에 선택 기기 정보 필드를 맞춘다. [원본 파일](../../../backend/src/test/java/com/wuxiamate/growth/SessionRewardTest.java)

```java
// 수정
package com.wuxiamate.growth;
// … 기존 구현 생략

// 수정
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
// … 기존 구현 생략

// 수정
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
// … 기존 구현 생략

// 수정
class SessionRewardTest {
// … 기존 구현 생략

// 수정
	private UUID start(User user, SessionKind kind) {
		boolean seclusion = kind == SessionKind.SECLUSION;
		var request = new StartFocusSessionRequest(UUID.randomUUID(), UUID.randomUUID(), kind, "성장 검증",
				seclusion ? 3000 : null, seclusion ? SessionPlace.CAVE : SessionPlace.YARD,
				Instant.now().minusSeconds(90_000).atOffset(ZoneOffset.UTC), null, null, null);
		return focusSessionService.start(user.getId(), request).session().getId();
	}

	private void finish(UUID sessionId, int focus, int away, String endReason) {
// … 기존 구현 생략
```
