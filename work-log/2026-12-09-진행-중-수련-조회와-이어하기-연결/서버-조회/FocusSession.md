# FocusSession.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/FocusSession.java)

## 역할과 변경 내용

조회 결과에 필요한 종료 시각·순공·종료 사유를 담는다.

## 핵심 코드

```java
// 수정 또는 추가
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
	private Instant endedAt;
	private Integer focusSeconds;
	private String endReason;

	private Instant updatedAt;
```
