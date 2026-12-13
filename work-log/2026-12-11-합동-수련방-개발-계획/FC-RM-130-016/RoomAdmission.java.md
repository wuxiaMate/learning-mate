# RoomAdmission.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomAdmission.java)

입장과 멤버를 유지한 채 자리와 입장별 동의를 같은 트랜잭션에서 갱신한다.

```java
public class RoomAdmission {
  @Transactional
  public RoomEntry.Participation updateSeat(UUID roomId, UUID userId, RoomSeatUpdateRequest request) {
    // ... 사용자·방 잠금과 입장·버전 검증 생략
    Instant consentedAt = choice.consentedAt(now);
    writeSeat(member, nickname(request.nickname(), member.nickname()), request.statusMessage(), choice, now);
    roomDao.updateParticipationConsent(participation.id(), consentedAt);
    return new RoomEntry.Participation(participation.id(), entry(room, userId), choice.displayMode());
  }
}
```
