# RoomSettingsRequest.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSettingsRequest.java)

설정에 필요한 값, 방 버전, 비밀번호 유지·변경·해제 조합을 검증한다.

```java
public record RoomSettingsRequest(/* ... 설정 필드 생략 */) {
  @AssertTrue
  public boolean isPasswordActionValid() {
    return (passwordAction == PasswordAction.SET) == (password != null);
  }
  // ... 비밀번호 동작과 목표시간 검증 생략
}
```
