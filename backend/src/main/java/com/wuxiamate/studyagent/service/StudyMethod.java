package com.wuxiamate.studyagent.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.wuxiamate.user.dto.Occupation;

/** 미리 조사한 공부법(과목 순서·비중·규칙)과 참고한 글의 출처 */
public record StudyMethod(Content content, List<Source> sources) {

	/** 안내 문구 프롬프트에 넘길 규칙 수 */
	private static final int RULES_MAX = 6;

	/** 판단 프롬프트의 결과 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Content(List<String> subjectOrder, Map<String, Integer> subjectWeight, List<Rule> methods,
			List<Rule> review, Map<String, List<Rule>> byLifestyle) {
	}

	/** 규칙 하나와 근거 글 번호 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Rule(String rule, List<Integer> sources) {
	}

	/** 참고한 글 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Source(String title, String url, LocalDate published) {
	}

	/** 1. 직업 묶음의 조언을 먼저 두고 공부·복습 방법을 번갈아 최대 6개 */
	public List<String> rules(Occupation occupation) {
		var rules = new ArrayList<Rule>();
		String lifestyle = lifestyle(occupation);
		if (lifestyle != null && content.byLifestyle() != null) {
			rules.addAll(Objects.requireNonNullElse(content.byLifestyle().get(lifestyle), List.of()));
		}
		for (int index = 0; index < RULES_MAX; index++) {
			if (index < content.methods().size()) rules.add(content.methods().get(index));
			if (index < content.review().size()) rules.add(content.review().get(index));
		}
		return rules.stream().map(Rule::rule).distinct().limit(RULES_MAX).toList();
	}

	/** 1. 하루 공부 시간이 비슷한 직업끼리 묶음, 기타·미입력은 null (공통 조언만 사용) */
	static String lifestyle(Occupation occupation) {
		return switch (occupation) {
		case null -> null;
		case EMPLOYEE, CAREER_CHANGER, PUBLIC_OFFICIAL, PROFESSIONAL, SELF_EMPLOYED, FREELANCER, SOLDIER, HOMEMAKER ->
			"worker";
		case UNIVERSITY_STUDENT, SECONDARY_STUDENT, GRADUATE_STUDENT -> "student";
		case JOB_SEEKER, EXAM_RETAKER, CIVIL_EXAM_PREP -> "fulltime";
		case OTHER -> null;
		};
	}
}
