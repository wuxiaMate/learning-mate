# UserServiceImpl.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/user/service/UserServiceImpl.java)

계정 상태와 로그인 세션 갱신 전에 방 멤버십을 종료한다. 수련 종료와 방 종료를 계정 탈퇴 요청의 같은 트랜잭션에 담는다.

```java
public class UserServiceImpl implements UserService {
    private void withdrawLocked(UUID userId) {
        User user = userDao.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (user.getStatus() != User.Status.ACTIVE) return;
        var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
        sessionEndService.endForWithdrawal(userId, now);
        roomAdministration.withdrawFromRooms(userId, now);
        user.withdraw(now);
        userDao.updateStatus(user, now);
        userDao.deleteLoginSessions(userId);
    }
}
```
