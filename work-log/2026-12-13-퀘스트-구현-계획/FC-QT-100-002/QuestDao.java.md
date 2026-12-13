# QuestDao.java · FC-QT-100-002

[원본](../../../backend/src/main/java/com/wuxiamate/quest/dao/QuestDao.java) · [작업 기록](../README.md)

수령 코드 목록을 조회한다. 로그인 회원의 일일 퀘스트 4개와 수령 상태 조회에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.dao;

import java.time.Instant;
// 수정 · 수령 코드 목록을 조회한다
import java.time.LocalDate;
import com.wuxiamate.quest.enums.QuestPeriod;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface QuestDao {
	record Session(Instant startedAt, Instant endedAt, int seconds, String kind, String place,
			UUID subjectId, boolean exam, boolean note) {}

	List<Session> sessions(UUID userId, Instant from, Instant to);
	List<String> claimed(UUID userId, QuestPeriod period, LocalDate start);
	int entries(UUID userId, Instant from, Instant to);
}
```
