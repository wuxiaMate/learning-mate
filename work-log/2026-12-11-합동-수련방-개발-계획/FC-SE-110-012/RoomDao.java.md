# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

계정의 모든 활성 방, 후임자 선택, 계정 기록 정리에 필요한 매퍼 인터페이스다.

```java
@Mapper
public interface RoomDao {
    // ... 기존 구현 생략
    List<UUID> findActiveRoomIds(UUID userId);
    Optional<WithdrawalSuccessor> pickWithdrawalSuccessor(UUID roomId);
    void deleteUserParticipations(UUID userId);
    void deleteUserMemberships(UUID userId);
}
```
