# SessionState.java · 현재 측정 상태

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/enums/SessionState.java](../../../backend/src/main/java/com/wuxiamate/focus/enums/SessionState.java)에서 확인할 수 있다.

## 역할과 변경 내용

수련의 현재 측정 상태인 집중·자리 비움·판정 불가·일시정지를 표현한다.

## 핵심 코드

```java
public enum SessionState {
    FOCUS,
    PAUSED,
    AWAY,
    UNKNOWN
}
```
