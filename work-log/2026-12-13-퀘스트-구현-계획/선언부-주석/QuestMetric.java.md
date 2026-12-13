# QuestMetric.java · 선언부-주석

[원본](../../../backend/src/main/java/com/wuxiamate/quest/enums/QuestMetric.java) · [작업 기록](../README.md)

목록 JSON의 지표 이름과 표시 단위 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.enums;

// 수정 · 목록 JSON의 지표 이름과 표시 단위 역할을 선언에 명시했다
/** 목록 JSON의 지표 이름과 표시 단위 */
public enum QuestMetric {
	todayMinutes("분"), todaySessions, todayBreathing, todayNotes("건"), todayMorning, todayGoal,
	weekMinutes("분"), weekDays("일"), weekSessions, weekBreathing, weekMorning, weekNight,
	placeWaterfall, placeCave, placeChamber, placePavilion, weekSubjects("개"), weekLong60,
	weekLong90, weekGoalDays("일"), weekExamSessions, weekNotes("건"), weekTogether;

	private final String unit;

	/** 1. 횟수 기본값 또는 지표별 표시 단위 지정 */
	QuestMetric() {
		this("회");
	}

	/** 1. 횟수 기본값 또는 지표별 표시 단위 지정 */
	QuestMetric(String unit) {
		this.unit = unit;
	}

	/** 1. 지표에 등록된 진행량 단위 반환 */
	public String unit() {
		return unit;
	}

	/**
	 * 1. 수련 일수·목표 달성 일수는 가입일부터 일요일까지 가능한 일수와 비교
	 * 2. 나머지 지표는 가입 첫 주에도 허용
	 */
	public boolean eligible(int days, int goal) {
		return this != weekDays && this != weekGoalDays || days >= goal;
	}
}
```
