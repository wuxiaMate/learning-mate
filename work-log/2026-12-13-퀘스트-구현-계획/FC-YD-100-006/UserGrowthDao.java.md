# UserGrowthDao.java · FC-YD-100-006

[원본](../../../backend/src/main/java/com/wuxiamate/growth/dao/UserGrowthDao.java) · [작업 기록](../README.md)

원장 기간 합계를 선언한다. 한국 날짜별 지급 원장으로 연무장 오늘 내공 표시에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.growth.dao;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.growth.dto.UserGrowth;
import com.wuxiamate.growth.enums.Realm;

@Mapper
public interface UserGrowthDao {

	Optional<UserGrowth> findById(@Param("userId") UUID userId);

// 수정 · 원장 기간 합계를 선언한다
	/** 1. 회원의 지정 기간 원장 합계 조회, 내역이 없으면 0 반환 */
	long sumLedger(@Param("userId") UUID userId, @Param("from") Instant from, @Param("to") Instant to);

	int insert(UserGrowth growth);

	/** 1. 읽었던 버전과 일치하는 성장 행의 내공·경지와 버전을 갱신 */
	int updateProgress(@Param("userId") UUID userId, @Param("version") int version,
			@Param("innerPower") long innerPower, @Param("realm") Realm realm, @Param("now") Instant now);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
```
