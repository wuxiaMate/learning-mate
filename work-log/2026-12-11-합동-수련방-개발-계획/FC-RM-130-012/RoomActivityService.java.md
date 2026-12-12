# RoomActivityService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomActivityService.java)

방 멤버만 페이지를 읽을 수 있게 검사하고 커서와 조회 크기를 검증한다.

```java
@Service
@RequiredArgsConstructor
public class RoomActivityService {
  @Transactional(readOnly = true)
  public Page recent(UUID roomId, UUID userId, UUID beforeId, int size) {
    if (size < 1 || size > 50) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    if (roomDao.findMember(roomId, userId).isEmpty()) throw notFound();
    // ... 커서 처리와 응답 생략
  }
}
```
