# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

현재 입장의 카메라 동의 갱신을 매퍼에 선언한다.

```java
public interface RoomDao {
  // ... 기존 조회와 저장 생략
  void updateParticipationConsent(@Param("id") UUID id, @Param("consentedAt") Instant consentedAt);
}
```
