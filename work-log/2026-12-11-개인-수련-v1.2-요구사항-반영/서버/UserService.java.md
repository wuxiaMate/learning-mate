# UserService.java

로그인 계정 탈퇴 계약을 추가한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/user/service/UserService.java)

```java
// 추가 또는 수정
public interface UserService {

	UserResponse getUser(UUID userId);

	void withdraw(UUID userId);

	UserResponse getUserByNickname(String nickname);

	boolean isNicknameAvailable(String nickname);
```
