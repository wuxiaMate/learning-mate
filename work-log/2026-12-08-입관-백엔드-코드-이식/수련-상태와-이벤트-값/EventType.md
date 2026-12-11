# EventType.java · 이벤트 종류

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/enums/EventType.java](../../../backend/src/main/java/com/wuxiamate/focus/enums/EventType.java)에서 확인할 수 있다.

## 역할과 변경 내용

DB가 받는 이벤트 종류를 표현한다. 이식한 입관 흐름에서는 `START`를 저장한다.

## 핵심 코드

```java
public enum EventType {
    START,
    FOCUS,
    AWAY,
    UNKNOWN,
    PAUSE,
    GOAL_REACHED,
    END
}
```
