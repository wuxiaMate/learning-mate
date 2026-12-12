# AccountPurgeServiceImpl.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/user/service/AccountPurgeServiceImpl.java)

계정 영구 삭제 시 퇴장·멤버십 이력을 사용자 참조보다 먼저 정리한다.

```java
public class AccountPurgeServiceImpl implements AccountPurgeService {
    private void deleteLocked(UUID userId) {
        // ... 기존 도메인 기록 정리 생략
        roomAdministration.purgeAccountHistory(userId);
        userDao.deleteById(userId);
    }
}
```
