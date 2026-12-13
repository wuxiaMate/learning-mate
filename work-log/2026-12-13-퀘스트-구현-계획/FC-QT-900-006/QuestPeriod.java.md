# QuestPeriod.java · FC-QT-900-006

[원본](../../../backend/src/main/java/com/wuxiamate/quest/enums/QuestPeriod.java) · [작업 기록](../README.md)

원장의 일일·주간 값을 구분한다. 서버에서 기간별 목록 검증과 회원별 고정 추첨에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 원장의 일일·주간 값을 구분한다
package com.wuxiamate.quest.enums;

public enum QuestPeriod {
	DAILY, WEEKLY
}
```
