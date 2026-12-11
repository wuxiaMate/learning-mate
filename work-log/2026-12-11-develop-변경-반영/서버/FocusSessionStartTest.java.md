# FocusSessionStartTest.java

기기 정보가 포함된 공통 입관 요청을 새 생성자 시그니처에 맞춘다. [원본 파일](../../../backend/src/test/java/com/wuxiamate/focus/FocusSessionStartTest.java)

```java
// 수정
package com.wuxiamate.focus;
// … 기존 구현 생략

// 수정
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
// … 기존 구현 생략

// 수정
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
// … 기존 구현 생략

// 수정
class FocusSessionStartTest {
// … 기존 구현 생략

// 수정
		return new StartFocusSessionRequest(clientKey, deviceId, SessionKind.SECLUSION,
				"집중 수련", 120, SessionPlace.CAVE, startedAt, "PC_WEB", "test-build", null);
	}
}
```
