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

	/** 1. 코드 포인트 기준으로 최대 길이까지 자름 */
	static String truncate(String value, int max) {
		if (value.codePointCount(0, value.length()) <= max) {
			return value;
		}
		return value.substring(0, value.offsetByCodePoints(0, max));
	}
}
