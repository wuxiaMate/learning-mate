# SessionStatus.java · 세션 진행 상태

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/enums/SessionStatus.java](../../../backend/src/main/java/com/wuxiamate/focus/enums/SessionStatus.java)에서 확인할 수 있다.

## 역할과 변경 내용

세션의 진행 중·종료·폐기 상태를 표현한다.

## 핵심 코드

```java
public enum SessionStatus {
    ACTIVE,
    ENDED,
    DISCARDED
}
```
