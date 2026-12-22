package com.wuxiamate.studyagent.service;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Subject;
import com.wuxiamate.studyagent.service.CurriculumSlots.Slot;
import com.wuxiamate.studyagent.service.StudyProgress.Entry;

/** 한 단계의 개념 또는 모의고사 1회독을 기준으로 남은 분량과 이번 주 범위를 정한다. */
public record StudyRoadmap(int total, int completed, int pending, int retry, int edited, int remainingMinutes,
		Integer availableMinutes, Integer latestScore, boolean lighter, int longestRequiredMinutes, List<String> weakSubjects,
		@JsonIgnore List<Work> work) {

	/** 공부 칸의 종류. STUDY는 강의가 있으면 LECTURE, 없으면 PRACTICE로 확정된다. */
	static final String STUDY = "STUDY";
	static final String REVIEW = "REVIEW";
	static final String MOCK = "MOCK";
	static final String RESUME = "RESUME";
	static final Unit WEEK_REVIEW = new Unit("review", "none", "이번 주 복습");
	private static final Pattern SUBJECT_NUMBER = Pattern.compile("([1-9])\\s*과목(?!\\s*(?:모두|전부|전체|다\\s))");

	public record Unit(String key, String subject, String scope) {}
	public record Work(Slot slot, Unit unit, String activity, String reason, int resumeMinutes, String previousTitle) {}

	// 한 과목에만 몰리지 않도록 과목별 첫 항목부터 한 바퀴씩 배치한다.
	static Map<String, Unit> units(List<Subject> subjects, String mode) {
		Map<String, Unit> units = new LinkedHashMap<>();
		boolean mock = "모의고사".equals(mode);
		int max = mock ? 1 : subjects.stream().mapToInt(s -> s.topics().size()).max().orElse(0);
		for (int i = 0; i < max; i++) {
			for (Subject subject : subjects) {
				if (!mock && i >= subject.topics().size()) continue;
				String key = subject.code() + "-" + i;
				String scope = subject.name() + (mock ? "" : " · " + subject.topics().get(i));
				units.put(key, new Unit(key, subject.code(), scope));
			}
		}
		if (mock) units.put("full", new Unit("full", "none", "전 범위"));
		return units;
	}

	/**
	 * 새 항목의 순서값
	 * 1. 모든 과목의 첫 항목을 먼저, 그다음은 비중이 큰 과목의 항목이 앞에 오도록 계산
	 * 2. 전 범위 모의고사는 마지막
	 */
	private static double turn(Unit unit, StudyMethod method) {
		if ("full".equals(unit.key())) return Double.MAX_VALUE;
		if ("none".equals(unit.subject()) || method == null) return 0;
		int index = Integer.parseInt(unit.key().substring(unit.key().indexOf('-') + 1));
		return index / (double) Math.clamp(method.content().subjectWeight().getOrDefault(unit.subject(), 3), 1, 5);
	}

	/** 1. 요청문에 과목 이름의 첫 단어·짧은 이름·"3과목"처럼 순서가 있으면 약한 과목 */
	private static Set<String> mentioned(List<Subject> subjects, String request) {
		var found = new HashSet<String>();
		for (Subject subject : subjects) {
			if (request.contains(subject.name().split(" ")[0]) || request.contains(subject.shortName())) found.add(subject.code());
		}
		var numbers = SUBJECT_NUMBER.matcher(request);
		while (numbers.find()) {
			int index = Integer.parseInt(numbers.group(1)) - 1;
			if (index < subjects.size()) found.add(subjects.get(index).code());
		}
		return found;
	}

	/**
	 * 한 주의 공부 칸마다 할 일 배정
	 * 1. 끝내지 못한 항목 → 약한 과목 → 공부법의 과목 순서·비중에 따른 새 항목
	 * 2. 개념은 칸이 4~9개면 마지막, 10개 이상이면 가운데와 마지막을 복습으로 사용
	 * 3. 모의고사는 3시간 칸에 전 범위를 하루 한 번까지 넣고, 넣지 않는 긴 칸은 1시간씩 나눔
	 */
	public static StudyRoadmap build(List<Subject> subjects, String mode, String request, StudyMethod method,
			List<Entry> entries, List<Slot> slots, LocalDate start, Integer daysLeft) {
		var units = units(subjects, mode);
		var latest = new LinkedHashMap<String, Entry>();
		Set<String> weak = new HashSet<>();
		Set<String> scored = new HashSet<>();
		Integer latestScore = null;
		int edited = 0;
		int shortened = 0;
		int recent = 0;
		int missed = 0;
		// 일정 내림차순. 이미 재배정한 항목은 최신 계획 하나로 판단한다.
		for (Entry e : entries) {
			if (e.edited()) edited++;
			if (mode.equals(e.mode()) && !"PENDING".equals(e.status()) && recent < 5) {
				recent++;
				if ("RETRY".equals(e.status())) missed++;
				if (e.edited() && e.current().minutes() < e.revisions().getFirst().minutes()) shortened++;
			}
			if (mode.equals(e.mode())) latest.putIfAbsent(e.unitKey(), e);
			if ("PENDING".equals(e.status())) continue;
			if (e.score() != null && latestScore == null) latestScore = e.score();
			String area = e.weakSubject() != null ? e.weakSubject() : e.unitKey().split("-")[0];
			if ((e.weakSubject() != null || e.score() != null) && scored.add(area)
					&& (e.weakSubject() != null || e.score() < 60)) weak.add(area);
		}
		weak.addAll(mentioned(subjects, request));
		boolean lighter = shortened >= 2 || recent >= 2 && missed * 2 >= recent;
		// 연결 실패 시 화면에서 만든 일반 과제도 미완료 상태라면 이어서 배정한다.
		Entry general = latest.get("general");
		if (general != null && "RETRY".equals(general.status())) {
			units.put("general", new Unit("general", "none", "지난 과제"));
		}
		var weakNames = subjects.stream().filter(s -> weak.contains(s.code())).map(Subject::name).toList();
		List<Unit> queue = new ArrayList<>();
		int completed = 0, pending = 0, retry = 0, remaining = 0;
		int longestRequired = 0;
		int longestSlot = slots.stream().mapToInt(Slot::minutes).max().orElse(0);
		for (Unit unit : units.values()) {
			Entry e = latest.get(unit.key());
			if (e != null && "DONE".equals(e.status())) {
				completed++;
				continue;
			}
			if (e != null && "PENDING".equals(e.status())) {
				pending++;
			} else {
				queue.add(unit);
				if (e != null) retry++;
				int needed = e == null ? ("full".equals(unit.key()) ? 180 : 60) : outstanding(e);
				if (needed > longestSlot) longestRequired = Math.max(needed, longestRequired);
			}
			remaining += e == null ? ("full".equals(unit.key()) ? 180 : 60) : outstanding(e);
		}
		List<String> order = method == null ? List.of() : method.content().subjectOrder();
		queue.sort(Comparator.<Unit>comparingInt(u -> latest.containsKey(u.key()) ? 0 : weak.contains(u.subject()) ? 1 : 2)
				.thenComparingDouble(u -> turn(u, method)).thenComparingInt(u -> order.indexOf(u.subject())));
		Integer available = null;
		if (daysLeft != null) {
			available = 0;
			for (Slot slot : slots) {
				int offset = (int) (slot.date().toEpochDay() - start.toEpochDay());
				available += slot.minutes() * (1 + (daysLeft - 1 - offset) / 7);
			}
		}
		List<Work> work = new ArrayList<>();
		boolean mock = "모의고사".equals(mode);
		// 낮은 점수로 마친 과목도 완료 횟수는 유지하고 별도 보강 한 번을 편성한다.
		List<Unit> boost = units.values().stream().filter(u -> !"none".equals(u.subject()) && weak.contains(u.subject()))
				.filter(u -> queue.stream().noneMatch(q -> q.subject().equals(u.subject())))
				.filter(u -> latest.containsKey(u.key()) && "DONE".equals(latest.get(u.key()).status()))
				.filter(u -> latest.get(u.key()).weakSubject() != null || latest.get(u.key()).score() != null
						&& latest.get(u.key()).score() < 60).toList();
		var extra = new ArrayList<>(boost);
		var revision = units.values().stream().filter(u -> !"full".equals(u.key()) && !"general".equals(u.key()))
				.filter(u -> !latest.containsKey(u.key()) || "DONE".equals(latest.get(u.key()).status()))
				.sorted(Comparator.comparing(u -> !weak.contains(u.subject()))).toList();
		int count = slots.size();
		var reviews = mock || count < 4 ? Set.<Integer>of() : count < 10 ? Set.of(count - 1) : Set.of(count / 2, count - 1);
		var ready = new ArrayDeque<>(slots);
		var fullDates = new HashSet<LocalDate>();
		int round = 0;
		while (!ready.isEmpty()) {
			Slot slot = ready.pollFirst();
			Unit catchUp = queue.stream().filter(u -> latest.containsKey(u.key())
					&& outstanding(latest.get(u.key())) <= slot.minutes()).findFirst().orElse(null);
			Unit fresh = queue.stream().filter(u -> !latest.containsKey(u.key()) && !"full".equals(u.key()))
					.findFirst().orElse(null);
			boolean full = false;
			if (mock && slot.hours() > 1 && (catchUp == null || outstanding(latest.get(catchUp.key())) <= 60)) {
				full = catchUp == null && extra.isEmpty() && slot.hours() >= 3 && !fullDates.contains(slot.date())
						&& (fresh == null || queue.contains(units.get("full")) && !weak.contains(fresh.subject()));
				if (!full) {
					slot.split().reversed().forEach(ready::addFirst);
					continue;
				}
			}
			Unit next;
			String activity = mock ? MOCK : STUDY;
			String reason;
			int resume = 0;
			String prior = null;
			if (reviews.contains(work.size())) {
				next = WEEK_REVIEW;
				activity = REVIEW;
				reason = "이번 주에 배운 내용을 자료 없이 떠올려요.";
			} else if (catchUp != null) {
				next = catchUp;
				Entry e = latest.get(next.key());
				activity = RESUME;
				resume = Math.min(slot.minutes(), outstanding(e));
				prior = e.current().title();
				reason = (e.edited() ? "수정한 일정" : "지난 일정") + "에서 남은 " + resume + "분을 먼저 이어가요.";
			} else if (!extra.isEmpty()) {
				next = extra.removeFirst();
				reason = "완료한 과목의 취약 유형을 한 번 더 점검해요.";
			} else if (full) {
				next = units.get("full");
				fullDates.add(slot.date());
				reason = "연속 3시간을 확보해 실전처럼 풀고 채점해요.";
			} else if (fresh != null) {
				next = fresh;
				reason = weak.contains(next.subject()) ? "취약 과목을 우선 배정했어요."
						: completed > 0 ? "완료한 범위 다음으로 넘어가요." : "아직 공부하지 않은 범위예요.";
			} else if (revision.isEmpty()) {
				next = WEEK_REVIEW;
				activity = REVIEW;
				reason = "예정된 과제를 제외하고 배운 범위를 복습해요.";
			} else {
				next = revision.get(round++ % revision.size());
				if (!mock) activity = REVIEW;
				reason = mock ? "과목을 한 바퀴 돌아 다시 실전 연습을 해요." : "예정된 과제를 제외하고 배운 범위를 복습해요.";
			}
			queue.remove(next);
			work.add(new Work(slot.withId("s" + (work.size() + 1)), next, activity, reason, resume, prior));
		}
		return new StudyRoadmap(units.size(), completed, pending, retry, edited, remaining, available,
				latestScore, lighter, longestRequired, weakNames, work);
	}

	private static int outstanding(Entry entry) {
		int target = entry.current().minutes();
		return entry.seconds() >= target * 60L ? target : target - (int) (entry.seconds() / 60);
	}
}
