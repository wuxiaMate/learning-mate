# FocusSession.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/FocusSession.java)

## 역할과 변경 내용

세션에 클라이언트 기기 종류와 앱 버전을 기록한다.

## 핵심 코드

```java
// 수정 또는 추가
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.dto.BaseTimeEntity;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.user.dto.User;

// ... 기존 구현 생략

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FocusSession extends BaseTimeEntity {

	private UUID id;

	private UUID userId;

	private int roundNo;

	private UUID clientKey;

	private SessionKind kind;

	private String title;

	private Integer targetSeconds;

	private SessionPlace placeCode;

	private String clientDeviceId;
	private String clientPlatform;
	private String clientAppVersion;

	private SessionStatus status;

	private SessionState currentState;

	private Instant startedAt;

	private Instant stateChangedAt;

	private Instant lastSeenAt;

	private Instant updatedAt;

// ... 기존 구현 생략

public static FocusSession start(User user, int roundNo, UUID clientKey, SessionKind kind, String title,
			Integer targetSeconds, SessionPlace placeCode, UUID clientDeviceId, String clientPlatform,
			String clientAppVersion, Instant startedAt, Instant receivedAt) {
		FocusSession session = new FocusSession(receivedAt);
		session.userId = user.getId();
		session.roundNo = roundNo;
		session.clientKey = clientKey;
		session.kind = kind;
		session.title = title;
		session.targetSeconds = targetSeconds;
		session.placeCode = placeCode;
		session.clientDeviceId = clientDeviceId.toString();
		session.clientPlatform = clientPlatform;
		session.clientAppVersion = clientAppVersion;
		session.status = SessionStatus.ACTIVE;
		session.currentState = SessionState.FOCUS;
		session.startedAt = startedAt.truncatedTo(ChronoUnit.MICROS);
		session.stateChangedAt = session.startedAt;
		session.lastSeenAt = receivedAt;
		return session;
	}
}
```
