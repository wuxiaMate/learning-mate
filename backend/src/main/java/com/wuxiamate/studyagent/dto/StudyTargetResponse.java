package com.wuxiamate.studyagent.dto;

import java.util.List;

import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Qualification;

/** 종목 검색 결과 한 건: 이름·등급·직무분야·시험 단계와 에이전트 맞춤 여부 */
public record StudyTargetResponse(String code, String name, String grade, String kind, String field,
		List<StageOption> stages, boolean agentReady) {

	/** 시험 단계 선택지 (순서, 이름, 형식) */
	public record StageOption(int seq, String label, String format) {
	}

	/** 1. 종목과 지식 유무로 응답 생성, 단계는 순서와 이름·형식만 공개 */
	public static StudyTargetResponse of(Qualification item, boolean agentReady) {
		var stages = item.stages().stream()
				.map(stage -> new StageOption(stage.seq(), stage.label(), stage.format()))
				.toList();
		return new StudyTargetResponse(item.code(), item.name(), item.grade(), item.kind(), item.field(), stages,
				agentReady);
	}
}
