package com.wuxiamate.studyagent.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.IntStream;

/** 주간 시간표 칸을 시작일부터 그 주 일요일까지의 날짜·시간 구간으로 바꾼다. */
public final class CurriculumSlots {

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

		/** 1. 1시간짜리 구간으로 나눔 */
		List<Slot> split() {
			return IntStream.range(0, hours).mapToObj(offset -> new Slot(slotId, date, weekday, startHour + offset, 1)).toList();
		}

		Slot withId(String id) {
			return new Slot(id, date, weekday, startHour, hours);
		}
	}

	private CurriculumSlots() {
	}

	/**
	 * 칸 → 구간 변환
	 * 1. "요일-시" 칸을 요일별 시각 집합으로 모음 (중복 칸 무시), 오늘 이미 시작한 시각은 제외
	 * 2. 요일마다 이어지는 시각을 한 구간(시작 시, 시간 수)으로 합침
	 * 3. 시작일부터 그 주 일요일까지 날짜의 요일에 해당하는 구간을 시간순으로 나열하고 s1부터 ID 부여
	 *    (한 주는 월요일~일요일, 화요일에 시작하면 6일)
	 */
	public static List<Slot> build(LocalDate startDate, List<String> cells, LocalDateTime now) {
		Map<Integer, TreeSet<Integer>> byDay = new TreeMap<>();
		for (String cell : cells) {
			String[] parts = cell.split("-");
			byDay.computeIfAbsent(Integer.parseInt(parts[0]), day -> new TreeSet<>()).add(Integer.parseInt(parts[1]));
		}
		var result = new ArrayList<Slot>();
		LocalDate sunday = startDate.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
		for (LocalDate day = startDate; !day.isAfter(sunday); day = day.plusDays(1)) {
			LocalDate date = day;
			int weekday = date.getDayOfWeek().getValue() - 1;
			var hours = new TreeSet<>(byDay.getOrDefault(weekday, new TreeSet<>()));
			hours.removeIf(hour -> date.atTime(hour, 0).isBefore(now));
			for (int[] range : ranges(hours)) {
				result.add(new Slot("s" + (result.size() + 1), date, weekday, range[0], range[1]));
			}
		}
		return result;
	}

	/** 개념은 1시간씩, 모의고사는 3시간까지 묶어 채점 시간을 확보한다. */
	static List<Slot> learningBlocks(List<Slot> slots, String mode, List<StudyProgress.Entry> history) {
		// 사용자가 연장한 과제는 남은 시간을 담을 수 있게 긴 구간을 보존한다.
		int limit = "개념".equals(mode) ? 1 : 3;
		var seen = new java.util.HashSet<String>();
		for (var entry : history) {
			if (mode.equals(entry.mode()) && seen.add(entry.unitKey()) && "RETRY".equals(entry.status())) {
				limit = Math.max(limit, (entry.current().minutes() + 59) / 60);
			}
		}
		List<Slot> result = new ArrayList<>();
		for (Slot slot : slots) {
			for (int offset = 0; offset < slot.hours(); offset += limit) {
				result.add(new Slot("s" + (result.size() + 1), slot.date(), slot.weekday(),
						slot.startHour() + offset, Math.min(limit, slot.hours() - offset)));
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
