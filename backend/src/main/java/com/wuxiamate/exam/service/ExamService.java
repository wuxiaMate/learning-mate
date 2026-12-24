package com.wuxiamate.exam.service;

import java.util.List;
import java.util.UUID;

import com.wuxiamate.exam.dto.request.ExamSaveRequest;
import com.wuxiamate.exam.dto.response.ExamResponse;

/** 사용자별 시험 관리 */
public interface ExamService {

	/** 1. 숨기지 않은 소유 시험을 날짜순으로 반환 */
	List<ExamResponse> list(UUID userId);

	/** 1. 소유 과목을 연결해 시험 저장 (과목 없음 404 SUBJECT_NOT_FOUND) */
	ExamResponse create(UUID userId, ExamSaveRequest body);

	/** 1. 소유 시험 정보와 과목 연결 교체 (대상 없음 404 EXAM_NOT_FOUND) */
	ExamResponse update(UUID userId, UUID examId, ExamSaveRequest body);

	/** 1. 소유 시험 숨김 (대상 없음 404 EXAM_NOT_FOUND) */
	void delete(UUID userId, UUID examId);
}
