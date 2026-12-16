# RoomNoticeService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomNoticeService.java)

공지 등록 활동에 작성자 외래 키가 필요하므로 방보다 작성자 계정을 먼저 잠근다. 같은 계정의 탈퇴와 공지 저장이 마주할 때 잠금 순서를 일치시킨다.

```java
public class RoomNoticeService {
    @Transactional
    public Board post(UUID roomId, UUID userId, NoticeRequest request) {
        userDao.findByIdForUpdate(userId).filter(user -> user.getStatus() == User.Status.ACTIVE)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
        var member = lockHost(roomId, userId);
        // ... 공지와 활동 저장 생략
        return board(roomId, userId);
    }
}
```
