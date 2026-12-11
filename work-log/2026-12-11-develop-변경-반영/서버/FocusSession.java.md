# FocusSession.java

planId와 기기 플랫폼·버전을 함께 저장한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/FocusSession.java)

```java
// 수정
package com.wuxiamate.focus.dto;
// … 기존 구현 생략

// 수정
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
// … 기존 구현 생략

// 수정
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.focus.enums.SessionState;
// … 기존 구현 생략

// 수정
public class FocusSession extends BaseTimeEntity {

	private UUID id;

	private UUID userId;

	private int roundNo;

	private UUID clientKey;
// … 기존 구현 생략

// 수정
	public static FocusSession start(User user, int roundNo, UUID clientKey, SessionKind kind, String title,
			Integer targetSeconds, SessionPlace placeCode, UUID clientDeviceId, String clientPlatform,
			String clientAppVersion, Instant startedAt, Instant receivedAt, UUID planId) {
		FocusSession session = new FocusSession(receivedAt);
		session.userId = user.getId();
		session.roundNo = roundNo;
		session.clientKey = clientKey;
		session.kind = kind;
		session.title = title;
// … 기존 구현 생략
```
