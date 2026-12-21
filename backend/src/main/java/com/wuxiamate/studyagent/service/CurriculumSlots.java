package com.wuxiamate.studyagent.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/** 주간 시간표 칸을 시작일부터 7일 동안의 날짜·시간 구간으로 바꾼다. */
public final class CurriculumSlots {

	public static final int DAYS = 7;
	private static final String[] WEEKDAYS = { "월", "화", "수", "목", "금", "토", "일" };

	/** 구간 하나: 입력 순서 ID, 날짜, 요일(0=월), 시작 시, 시간 수 */
	public record Slot(String slotId, LocalDate date, int weekday, int startHour, int hours) {

		/** 1. 시작 시각 "HH:00" */
		public String time() {
			return "%02d:00".formatted(startHour);
		}

		/** 1. 끝 시각 "HH:00", 24시는 다음 날 "00:00" */
		public String end() {
			return "%02d:00".formatted((startHour + hours) % 24);
		}

		/** 1. 구간 길이(분) */
		public int minutes() {
			return hours * 60;
		}

		/** 1. 요일 한 글자 */
		public String weekdayLabel() {
			return WEEKDAYS[weekday];
		}
	}

	private CurriculumSlots() {
	}

	/**
	 * 칸 → 구간 변환
	 * 1. "요일-시" 칸을 요일별 시각 집합으로 모음 (중복 칸 무시)
	 * 2. 요일마다 이어지는 시각을 한 구간(시작 시, 시간 수)으로 합침
	 * 3. 시작일부터 7일 동안 날짜의 요일에 해당하는 구간을 시간순으로 나열하고 s1부터 ID 부여
	 */
	public static List<Slot> build(LocalDate startDate, List<String> cells) {
		Map<Integer, TreeSet<Integer>> byDay = new TreeMap<>();
		for (String cell : cells) {
			String[] parts = cell.split("-");
			byDay.computeIfAbsent(Integer.parseInt(parts[0]), day -> new TreeSet<>()).add(Integer.parseInt(parts[1]));
		}
		var result = new ArrayList<Slot>();
		for (int offset = 0; offset < DAYS; offset++) {
			LocalDate date = startDate.plusDays(offset);
			int weekday = date.getDayOfWeek().getValue() - 1;
			for (int[] range : ranges(byDay.getOrDefault(weekday, new TreeSet<>()))) {
				result.add(new Slot("s" + (result.size() + 1), date, weekday, range[0], range[1]));
			}
		}
		return result;
	}

	/** 1. 정렬된 시각을 이어지는 [시작, 시간 수] 묶음으로 변환 */
	private static List<int[]> ranges(TreeSet<Integer> hours) {
		var ranges = new ArrayList<int[]>();
		for (int hour : hours) {
			int[] last = ranges.isEmpty() ? null : ranges.getLast();
			if (last != null && last[0] + last[1] == hour) {
				last[1] += 1;
			} else {
				ranges.add(new int[] { hour, 1 });
			}
		}
		return ranges;
	}
}
