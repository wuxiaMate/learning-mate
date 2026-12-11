# UserDao.java

탈퇴한 계정의 로그인 세션을 정리하는 매퍼를 선언한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/user/dao/UserDao.java)

```java
package com.wuxiamate.user.dao;
public interface UserDao {

// ... 기존 구현 생략

// 추가 또는 수정
	int updateNickname(@Param("user") User user, @Param("now") Instant now);

	int updateStatus(@Param("user") User user, @Param("now") Instant now);

	void deleteLoginSessions(@Param("userId") UUID userId);
	int deleteById(@Param("userId") UUID userId);
}
```
