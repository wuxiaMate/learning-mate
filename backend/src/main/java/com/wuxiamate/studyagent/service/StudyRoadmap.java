package com.wuxiamate.studyagent.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Subject;
import com.wuxiamate.studyagent.service.CurriculumSlots.Slot;
import com.wuxiamate.studyagent.service.StudyProgress.Entry;

/** 한 단계의 개념 또는 모의고사 1회독을 기준으로 남은 분량과 이번 주 범위를 정한다. */
public record StudyRoadmap(int total, int completed, int pending, int retry, int edited, int remainingMinutes,
		Integer availableMinutes, Integer latestScore, boolean lighter, int longestRequiredMinutes, List<String> weakSubjects, List<Work> work) {
	public record Unit(String key, String subject, String scope) {}
	public record Work(String slotId, Unit unit, String reason, int resumeMinutes, String previousTitle) {}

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

	public static StudyRoadmap build(List<Subject> subjects, String mode, String request, List<Entry> entries,
			List<Slot> slots, LocalDate start, Integer daysLeft) {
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
		for (Subject subject : subjects) {
			if (request.contains(subject.name().split(" ")[0])) weak.add(subject.code());
		}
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
		queue.sort(Comparator.comparingInt(u -> latest.containsKey(u.key()) ? 0 : weak.contains(u.subject()) ? 1 : 2));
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
		int review = 0;
		var revision = units.values().stream().filter(u -> !"full".equals(u.key()) && !"general".equals(u.key()))
				.filter(u -> !latest.containsKey(u.key()) || "DONE".equals(latest.get(u.key()).status()))
				.sorted(Comparator.comparing(u -> !weak.contains(u.subject()))).toList();
		for (Slot slot : slots) {
			boolean longMock = mock && slot.minutes() >= 180;
			Unit next = queue.stream().filter(u -> latest.containsKey(u.key())
					? outstanding(latest.get(u.key())) <= slot.minutes()
					: !"full".equals(u.key()) || longMock).findFirst().orElse(null);
			boolean catchUp = next != null && latest.containsKey(next.key());
			boolean boostNow = !catchUp && !extra.isEmpty();
			if (boostNow) next = extra.removeFirst();
			else if (longMock && !catchUp && !latest.containsKey("full") && queue.contains(units.get("full"))
					&& (next == null || !weak.contains(next.subject()))) next = units.get("full");
			String reason;
			int resume = 0;
			String prior = null;
			if (boostNow) {
				reason = "완료한 과목의 취약 유형을 한 번 더 점검해요.";
			} else if (next == null) {
				next = revision.isEmpty() ? new Unit("general", "none", "누적 오답") : revision.get(review++ % revision.size());
				reason = "예정된 과제를 제외하고 배운 범위를 복습해요.";
			} else if (catchUp) {
				Entry e = latest.get(next.key());
				resume = Math.min(slot.minutes(), outstanding(e));
				prior = e.current().title();
				reason = (e.edited() ? "수정한 일정" : "지난 일정") + "에서 남은 " + resume + "분을 먼저 이어가요.";
			} else if ("full".equals(next.key())) {
				reason = "연속 3시간을 확보해 실전처럼 풀고 채점해요.";
			} else if (weak.contains(next.subject())) {
				reason = "취약 과목을 우선 배정했어요.";
			} else {
				reason = completed > 0 ? "완료한 범위 다음으로 넘어가요." : "아직 공부하지 않은 범위예요.";
			}
			queue.remove(next);
			work.add(new Work(slot.slotId(), next, reason, resume, prior));
		}
		return new StudyRoadmap(units.size(), completed, pending, retry, edited, remaining, available,
				latestScore, lighter, longestRequired, weakNames, work);
	}

	private static int outstanding(Entry entry) {
		int target = entry.current().minutes();
		return entry.seconds() >= target * 60L ? target : target - (int) (entry.seconds() / 60);
	}
}
