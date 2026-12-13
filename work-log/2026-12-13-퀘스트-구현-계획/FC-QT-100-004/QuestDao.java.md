# QuestDao.java · FC-QT-100-004

[원본](../../../backend/src/main/java/com/wuxiamate/quest/dao/QuestDao.java) · [작업 기록](../README.md)

메모와 시험은 유무만 읽는다. 종료일 기준 주간·일일 진행 지표 23개 계산에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 메모와 시험은 유무만 읽는다
package com.wuxiamate.quest.dao;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface QuestDao {
	record Session(Instant startedAt, Instant endedAt, int seconds, String kind, String place,
			UUID subjectId, boolean exam, boolean note) {}

	List<Session> sessions(UUID userId, Instant from, Instant to);
	int entries(UUID userId, Instant from, Instant to);
}
```
