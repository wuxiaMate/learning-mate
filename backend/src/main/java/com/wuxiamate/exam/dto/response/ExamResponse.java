package com.wuxiamate.exam.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.exam.dto.Exam;

/** 시험 날짜 및 연결 과목, 학습 에이전트에서 추가했는지를 포함하는 관리 화면 응답 */
public record ExamResponse(UUID id, String name, LocalDate examDate, boolean studyAgent, List<UUID> subjectIds) {

	/** 1. 조회·저장 모델을 API 응답으로 변환하고 과목 ID 목록 복사 */
	public static ExamResponse from(Exam exam) {
		return new ExamResponse(exam.getId(), exam.getName(), exam.getExamDate(), exam.isStudyAgent(),
				List.copyOf(exam.getSubjectIds()));
	}
}
