# SessionEventTest.java · 시작 이벤트 단위 테스트

원본 파일은 [backend/src/test/java/com/wuxiamate/focus/entity/SessionEventTest.java](../../../backend/src/test/java/com/wuxiamate/focus/entity/SessionEventTest.java)에서 확인할 수 있다.

## 역할과 변경 내용

기존 시작 이벤트 테스트를 옮겼다. 세션 참조·발생 시각·이벤트 UUID·첫 순번·출처를 검증한다.

## 핵심 코드

```java
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
// ... 테스트 입력과 도메인 import 생략

class SessionEventTest {
    @Test
    void startCreatesEventWithSessionStartTime() {
        // ... 시작 시각과 폐관 세션 준비 생략
        SessionEvent event = SessionEvent.start(session);

        assertEquals(EventType.START, event.getType());
        assertEquals(startedAt, event.getOccurredAt());
        // 추가: 첫 이벤트 순번과 사용자 출처를 확인한다.
        assertEquals(1, event.getSeq());
        assertEquals(EventSource.USER, event.getSource());
        // ... 이벤트 UUID와 사유 필드 검사 생략
    }
}
```
