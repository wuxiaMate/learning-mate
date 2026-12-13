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
