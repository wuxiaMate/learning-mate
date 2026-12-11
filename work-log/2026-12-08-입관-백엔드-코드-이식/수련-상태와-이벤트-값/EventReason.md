# EventReason.java · 판정 불가·일시정지 사유

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/enums/EventReason.java](../../../backend/src/main/java/com/wuxiamate/focus/enums/EventReason.java)에서 확인할 수 있다.

## 역할과 변경 내용

기존 `UnknownReason`을 새 DB의 이벤트 사유에 맞췄다. 판정 불가 사유와 연결·숨김에 따른 일시정지 사유를 표현한다.

## 핵심 코드

```java
public enum EventReason {
    LOW_LIGHT,
    OCCLUDED,
    CAMERA_LOST,
    OTHER,
    OFFLINE,
    CONNECTION_GAP,
    HIDDEN
}
```
