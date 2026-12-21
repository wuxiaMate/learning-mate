package com.wuxiamate.studyagent.client;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 학습 에이전트 서버가 짠 초안 (검증 전 외부 입력으로 취급)
 * - items: 구간 ID마다 태그·과목 code·제목·설명
 * - searchKeywords: 유튜브 검색 주소로 바꿀 검색어
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AgentDraft(String weekGoal, Diagnosis diagnosis, List<Item> items, List<String> searchKeywords,
		String model, String promptVersion) {

	/** 응시 횟수, 약한 과목 code, 메모 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Diagnosis(Integer attempts, List<String> weakSubjects, String note) {
	}

	/** 구간 하나의 내용 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Item(String slotId, String tag, String subject, String title, String detail) {
	}
}
