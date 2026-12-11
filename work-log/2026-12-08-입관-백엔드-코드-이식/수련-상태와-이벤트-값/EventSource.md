# EventSource.java · 이벤트 출처

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/enums/EventSource.java](../../../backend/src/main/java/com/wuxiamate/focus/enums/EventSource.java)에서 확인할 수 있다.

## 역할과 변경 내용

이벤트 출처를 사용자·AI·시스템·복구로 구분한다.

## 핵심 코드

```java
public enum EventSource {
    USER,
    AI,
    SYSTEM,
    RECOVERY
}
```
