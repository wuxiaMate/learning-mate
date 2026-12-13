# QuestDao.java · FC-QT-100-005

[원본](../../../backend/src/main/java/com/wuxiamate/quest/dao/QuestDao.java) · [작업 기록](../README.md)

수령 근거와 원장 저장 연산을 정의한다. 수령 재검증과 원장·내공 단일 지급 구현에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.dao;

import java.time.Instant;
// 수정 · 수령 근거와 원장 저장 연산을 정의한다
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;

import com.wuxiamate.quest.enums.QuestPeriod;

@Mapper
public interface QuestDao {
	record Session(Instant startedAt, Instant endedAt, int seconds, String kind, String place,
			UUID subjectId, boolean exam, boolean note) {}

	List<Session> sessions(UUID userId, Instant from, Instant to);
	List<String> claimed(UUID userId, QuestPeriod period, LocalDate start);
	record Receipt(String version, int reward, Instant claimedAt) {}

	Receipt receipt(UUID userId, QuestPeriod period, LocalDate start, String code);
	void insertClaim(UUID id, UUID userId, QuestPeriod period, LocalDate start, String code,
			String version, int goal, int value, int reward, Instant now);
	void insertLedger(UUID id, UUID userId, UUID claimId, int reward, Instant now);

	int entries(UUID userId, Instant from, Instant to);
}
```
