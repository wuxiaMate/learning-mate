# UserDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/user/dao/UserDao.java)

후임자 계정 행이 이미 잠겨 있으면 대기하지 않는 DAO 메서드를 제공한다.

```java
@Mapper
public interface UserDao {
    Optional<User> findByIdForUpdateNowait(@Param("userId") UUID userId);
}
```
