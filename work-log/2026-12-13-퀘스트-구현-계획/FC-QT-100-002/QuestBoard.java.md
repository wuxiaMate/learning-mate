# QuestBoard.java · FC-QT-100-002

[원본](../../../backend/src/main/java/com/wuxiamate/quest/dto/response/QuestBoard.java) · [작업 기록](../README.md)

서버 시각과 과제별 표시 정보를 정의한다. 로그인 회원의 일일 퀘스트 4개와 수령 상태 조회에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 서버 시각과 과제별 표시 정보를 정의한다
package com.wuxiamate.quest.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.wuxiamate.quest.enums.QuestPeriod;

public record QuestBoard(Instant serverTime, Page daily) {
	public record Page(QuestPeriod periodType, LocalDate periodStart, Instant expiresAt, String catalogVersion,
			int candidateCount, int drawCount, int daysLeft, List<Item> quests) {}

	public enum Status { IN_PROGRESS, CLAIMABLE, CLAIMED }

	public record Item(String id, String title, String unit, int current, int goal, int reward, Status status) {}
}
```
