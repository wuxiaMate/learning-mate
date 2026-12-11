# UserSettingsDao.java

수련 환경 JSON 조회와 버전 조건부 저장을 제공한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/user/dao/UserSettingsDao.java)

```java
// 추가 또는 수정
package com.wuxiamate.user.dao;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;

// ... 기존 구현 생략

// 추가 또는 수정
public interface UserSettingsDao {

	Optional<UserSettings> findById(@Param("userId") UUID userId);

	String findTrainingSetup(@Param("userId") UUID userId, @Param("kind") String kind);

	int updateTrainingSetup(@Param("userId") UUID userId, @Param("kind") String kind,
			@Param("setup") String setup, @Param("version") int version, @Param("now") Instant now);

	int insert(UserSettings settings);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
```
