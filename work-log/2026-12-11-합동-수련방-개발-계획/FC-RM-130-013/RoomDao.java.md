# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

요청의 비밀번호 원문 대신 해시를 쓰기 매퍼에 전달한다.

```java
public interface RoomDao {
  void updateSettings(SettingsUpdate settings);
  record SettingsUpdate(UUID roomId, String name, RoomCategory category, int goalMinutes, int capacity,
      String description, String nicknameRule, String passwordHash, Instant now) {
  }
}
```
