# QuestMetric.java · FC-QT-900-006

[원본](../../../backend/src/main/java/com/wuxiamate/quest/enums/QuestMetric.java) · [작업 기록](../README.md)

지표 단위와 첫 주 일수 조건을 정의한다. 서버에서 기간별 목록 검증과 회원별 고정 추첨에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 지표 단위와 첫 주 일수 조건을 정의한다
package com.wuxiamate.quest.enums;

public enum QuestMetric {
	todayMinutes("분"), todaySessions, todayBreathing, todayNotes("건"), todayMorning, todayGoal,
	weekMinutes("분"), weekDays("일"), weekSessions, weekBreathing, weekMorning, weekNight,
	placeWaterfall, placeCave, placeChamber, placePavilion, weekSubjects("개"), weekLong60,
	weekLong90, weekGoalDays("일"), weekExamSessions, weekNotes("건"), weekTogether;

	private final String unit;

	QuestMetric() {
		this("회");
	}

	QuestMetric(String unit) {
		this.unit = unit;
	}

	public String unit() {
		return unit;
	}

	public boolean eligible(int days, int goal) {
		return this != weekDays && this != weekGoalDays || days >= goal;
	}
}
```
