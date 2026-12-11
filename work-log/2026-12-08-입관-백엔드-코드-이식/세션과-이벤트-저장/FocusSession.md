# FocusSession.java · 세션 초기화와 DB 매핑

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/entity/FocusSession.java](../../../backend/src/main/java/com/wuxiamate/focus/entity/FocusSession.java)에서 확인할 수 있다.

## 역할과 변경 내용

`focus_sessions`의 입관 필드를 매핑한다. `start()`에서 `ACTIVE`와 `FOCUS`를 초기화하고, 시작·상태 전환 시각은 클라이언트 시각, 마지막 연락 시각은 서버 시각을 사용한다.

## 핵심 코드

```java
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;
// ... JPA·도메인 import 생략

@Entity
@Table(name = "focus_sessions")
public class FocusSession extends BaseTimeEntity {
    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "round_no", nullable = false)
    private int roundNo;

    @Column(name = "client_key", nullable = false)
    private UUID clientKey;

    // ... 사용자·수련 설정·상태의 DB 매핑 생략

    public static FocusSession start(User user, int roundNo, UUID clientKey, SessionKind kind, String title,
            Integer targetSeconds, SessionPlace placeCode, UUID clientDeviceId, Instant startedAt, Instant receivedAt) {
        FocusSession session = new FocusSession();
        // ... 사용자·회차·수련 설정 할당 생략
        session.clientDeviceId = clientDeviceId.toString();
        session.status = SessionStatus.ACTIVE;
        session.currentState = SessionState.FOCUS;
        // 수정: 시작·상태 전환 시각과 서버 마지막 연락 시각을 각각 기록한다.
        session.startedAt = startedAt;
        session.stateChangedAt = startedAt;
        session.lastSeenAt = receivedAt;
        return session;
    }
}
```
