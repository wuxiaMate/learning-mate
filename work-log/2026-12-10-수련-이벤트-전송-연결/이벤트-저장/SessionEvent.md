# SessionEvent.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/SessionEvent.java)

일반 이벤트와 서버가 기록하는 연결 공백 표식을 저장할 행으로 만든다.

```java
// 수정
import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.focus.enums.EventReason;
import com.wuxiamate.focus.enums.EventSource;
import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.global.dto.BaseTimeEntity;
import com.wuxiamate.global.persistence.UuidV7;

// ... 기존 구현 생략

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SessionEvent extends BaseTimeEntity {

	private UUID id;

	private UUID sessionId;

	private UUID eventId;

	private int seq;

	private EventType type;

	private EventSource source;

	private EventReason reason;

	private Instant occurredAt;

// ... 기존 구현 생략

	public static SessionEvent record(UUID sessionId, UUID eventId, int seq, EventType type,
			EventSource source, EventReason reason, Instant occurredAt, Instant receivedAt) {
		SessionEvent event = new SessionEvent(receivedAt);
		event.sessionId = sessionId;
		event.eventId = eventId;
		event.seq = seq;
		event.type = type;
		event.source = source;
		event.reason = reason;
		event.occurredAt = occurredAt;
		return event;
	}
```
