# QuestBoard.java · FC-QT-100-003

[원본](../../../backend/src/main/java/com/wuxiamate/quest/dto/response/QuestBoard.java) · [작업 기록](../README.md)

주간 응답을 포함한다. 첫 주 가입일을 반영한 주간 15개 조회와 상태 배치에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.wuxiamate.quest.enums.QuestPeriod;

// 수정 · 주간 응답을 포함한다
public record QuestBoard(Instant serverTime, Page daily, Page weekly) {
	public record Page(QuestPeriod periodType, LocalDate periodStart, Instant expiresAt, String catalogVersion,
			int candidateCount, int drawCount, int daysLeft, List<Item> quests) {}

	public enum Status { IN_PROGRESS, CLAIMABLE, CLAIMED }

	public record Item(String id, String title, String unit, int current, int goal, int reward, Status status) {}
}
```
