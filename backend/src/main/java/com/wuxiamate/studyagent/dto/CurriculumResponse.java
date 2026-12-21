package com.wuxiamate.studyagent.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.studyagent.service.StudyRoadmap;

/**
 * 1주일 커리큘럼 생성 결과
 * - source: LLM(에이전트) 또는 RULE(규칙 기반 대체)
 * - grounded: 사람이 정리한 시험 지식으로 짰는지
 * - basis: 근거로 쓴 출제기준 판 (예: 출제기준 2027.1.1~2029.12.31)
 * - phase: 시험일까지 남은 기간 단계 (base·focus·final)
 * - exam: 단계 계산에 쓴 내 시험 (없으면 null)
 */
public record CurriculumResponse(String source, boolean grounded, String basis, String phase, Integer daysLeft, ExamRef exam,
		String weekGoal, Diagnosis diagnosis, List<Item> items, List<Material> materials, String notice,
		int remaining, StudyRoadmap roadmap) {

	/** 내 시험 요약 */
	public record ExamRef(UUID id, String name, LocalDate date) {
	}

	/** 자유 서술에서 뽑은 응시 횟수·약한 과목 이름·메모 */
	public record Diagnosis(int attempts, List<String> weakSubjects, String note) {
	}

	/** 구간 하나 = 계획 하나 (weekday 0=월) */
	public record Item(LocalDate date, int weekday, String time, String end, int minutes, String tag, String title,
			String detail) {
	}

	/** 학습자료 (kind: 공식·유튜브·수련) */
	public record Material(String kind, String title, String url) {
	}
}
