# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

권한과 정원, 버전 충돌, 해시 유지, 변경 이후 기존 멤버의 입장을 검증한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
  @Test
  void hostCanUpdateSettingsWithoutInvalidatingExistingMembers() throws Exception {
    // ... 방·멤버와 설정 준비 생략
    write("PATCH", hostCookie, path, changedPassword, 200);
    assertThat(get(path + "/entry", guestCookie, 200).path("data").path("passwordRequired").asBoolean()).isFalse();
    // ... 변경 기록 확인 생략
  }
}
```
