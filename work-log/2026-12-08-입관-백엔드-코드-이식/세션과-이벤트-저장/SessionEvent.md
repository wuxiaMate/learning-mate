# SessionEvent.java · 첫 START 이벤트 생성

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/entity/SessionEvent.java](../../../backend/src/main/java/com/wuxiamate/focus/entity/SessionEvent.java)에서 확인할 수 있다.

## 역할과 변경 내용

`session_events`의 이벤트 필드를 매핑한다. `start()`는 첫 순번 `1`과 별도의 이벤트 UUID로 `USER` 출처의 `START` 이벤트를 만든다. 발생 시각은 세션 시작 시각이다.

## 핵심 코드

```java
import java.util.UUID;
import com.wuxiamate.focus.enums.EventSource;
import com.wuxiamate.focus.enums.EventType;

public class SessionEvent extends BaseTimeEntity {
    // ... DB 매핑 필드 생략

    public static SessionEvent start(FocusSession session) {
        SessionEvent event = new SessionEvent();
        event.session = session;
        event.eventId = UUID.randomUUID();
        // 추가: 입관으로 생긴 첫 이벤트의 순번과 출처를 기록한다.
        event.seq = 1;
        event.type = EventType.START;
        event.source = EventSource.USER;
        event.occurredAt = session.getStartedAt();
        return event;
    }
}
```
