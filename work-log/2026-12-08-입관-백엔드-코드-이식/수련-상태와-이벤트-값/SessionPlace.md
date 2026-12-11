# SessionPlace.java · 수련 종류별 장소

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/enums/SessionPlace.java](../../../backend/src/main/java/com/wuxiamate/focus/enums/SessionPlace.java)에서 확인할 수 있다.

## 역할과 변경 내용

DB의 장소 코드 6개를 표현한다. `supports()`는 입관할 수련 종류에서 해당 장소를 사용할 수 있는지 확인한다.

## 핵심 코드

```java
public enum SessionPlace {
    CAVE(SessionKind.SECLUSION),
    CHAMBER(SessionKind.SECLUSION),
    WATERFALL(SessionKind.SECLUSION),
    PLUM(SessionKind.BREATHING),
    YARD(SessionKind.BREATHING),
    PAVILION(SessionKind.BREATHING);

    private final SessionKind kind;

    SessionPlace(SessionKind kind) {
        this.kind = kind;
    }

    public boolean supports(SessionKind kind) {
        return this.kind == kind;
    }
}
```
