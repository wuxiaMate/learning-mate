package com.wuxiamate.studyagent.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.wuxiamate.global.validation.InputLimits;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Subject;
import com.wuxiamate.studyagent.dto.CurriculumResponse.Item;
import com.wuxiamate.studyagent.service.CurriculumSlots.Slot;

/** 에이전트가 답하지 못할 때 학습 방식의 대체 주제를 구간마다 차례로 붙인다. */
public final class RuleBasedCurriculum {

	// 2027~2029 필기는 4과목 × 20문항. 실기 문항 수는 학습용 모의고사 구성값이다.
	private static final int WRITTEN_QUESTIONS = 80;
	private static final int PRACTICAL_PRACTICE_QUESTIONS = 20;
	private static final int WRITTEN_MINUTES = 120;
	private static final int PRACTICAL_MINUTES = 150;
	private static final Set<String> SUBJECT_TAGS = Set.of("개념", "기출", "실습");

	private RuleBasedCurriculum() {
	}

	/**
	 * 규칙 기반 커리큘럼
	 * 1. 구간 순서대로 학습 방식의 대체 주제(태그, 할 일)를 돌려 가며 배정
	 * 2. 시험 지식 과목이 있으면 개념·기출·실습 구간에 과목을 차례로 붙임
	 * 3. 제목은 "시험 이름 (과목:) 할 일", 계획 제목 최대 길이로 자름
	 */
	public static List<Item> build(CurriculumContext context) {
		if (context.roadmap() != null) return informationPlan(context);
		var topics = context.profile().fallback();
		List<Subject> subjects = context.subjects();
		var items = new ArrayList<Item>();
		int subjectIndex = 0;
		for (int index = 0; index < context.slots().size(); index++) {
			Slot slot = context.slots().get(index);
			var topic = topics.get(index % topics.size());
			String tag = topic.get(0);
			String title = context.display() + " " + topic.get(1);
			String detail = null;
			if (!subjects.isEmpty() && SUBJECT_TAGS.contains(tag)) {
				Subject subject = subjects.get(subjectIndex++ % subjects.size());
				title = context.display() + " " + subject.name() + ": " + topic.get(1);
				detail = String.join(", ", subject.topics());
			}
			items.add(new Item(slot.date(), slot.weekday(), slot.time(), slot.end(), slot.minutes(), tag,
					truncate(title, InputLimits.PLAN_TITLE_MAX), detail));
		}
		return items;
	}

	private static List<Item> informationPlan(CurriculumContext context) {
		var items = new ArrayList<Item>();
		boolean mock = "모의고사".equals(context.studyMode());
		boolean written = "written".equals(context.knowledgeStage().code());
		String format = written ? "필기 객관식" : "실기 필답형";
		var roadmap = context.roadmap();
		boolean reinforce = roadmap.lighter() || roadmap.latestScore() != null && roadmap.latestScore() < 60;
		for (Slot slot : context.slots()) {
			var work = roadmap.work().get(items.size());
			int minutes = slot.minutes();
			String scope = work.unit().scope();
			String title;
			String detail;
			if (work.resumeMinutes() > 0) {
				// 이어 풀기는 새 시험을 시작하지 않으므로 원래 과제와 잔여 시간을 유지한다.
				title = "이어서 · " + work.previousTitle().replaceFirst("^이어서 · ", "");
				int resume = work.resumeMinutes();
				detail = resume + "분 지난 과제의 남은 문제를 풀고 정답 수 기록"
						+ (resume < minutes ? " → " + (minutes - resume) + "분 오답 재풀이" : "");
			} else if (mock) {
				boolean full = "full".equals(work.unit().key());
				int solve = full ? (written ? WRITTEN_MINUTES : PRACTICAL_MINUTES)
						: minutes * (reinforce ? 1 : 2) / 3;
				int count = full ? (written ? WRITTEN_QUESTIONS : PRACTICAL_PRACTICE_QUESTIONS)
						: (written ? Math.min(20, solve * 2 / 3) : Math.max(1, solve / 10));
				int grade = full ? (minutes - solve) / 3 : (minutes - solve) / 2;
				title = format + " · " + scope + (full ? " 모의고사 " : " 부분 모의고사 ") + count + "문항";
				if (full) title += written ? " (과목당 20문항)" : " (연습 기준)";
				detail = "%d분 제한 풀이 → %d분 채점 및 정답률 기록 → %d분 오답 재풀이"
						.formatted(solve, grade, minutes - solve - grade);
			} else {
				int count = slot.hours() * (written ? (reinforce ? 3 : 5) : (reinforce ? 1 : 2));
				int practice = reinforce ? minutes / 3 : minutes / 2;
				title = scope + " 개념 정리와 " + format + " " + count + "문항";
				detail = "%d분 핵심 개념 %d개 정리 → %d분 예제 풀이 → %d분 백지 설명 및 오답 재풀이"
						.formatted(minutes / 3, slot.hours() * (reinforce ? 1 : 2), practice, minutes - minutes / 3 - practice);
			}
			items.add(new Item(slot.date(), slot.weekday(), slot.time(), slot.end(), minutes, mock ? "모의" : "개념",
					truncate(title, InputLimits.PLAN_TITLE_MAX), detail));
		}
		return items;
	}

	/** 1. 코드 포인트 기준으로 최대 길이까지 자름 */
	static String truncate(String value, int max) {
		if (value.codePointCount(0, value.length()) <= max) {
			return value;
		}
		return value.substring(0, value.offsetByCodePoints(0, max));
	}
}
