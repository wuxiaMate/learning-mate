package com.wuxiamate.exam.dao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.exam.dto.Exam;

/** 시험과 시험·과목 연결의 영속성 작업 */
@Mapper
public interface ExamDao {

	/** 1. 숨기지 않은 소유 시험과 연결 과목 조회 */
	List<Exam> findAllVisible(@Param("userId") UUID userId);

	/** 1. 수정할 시험의 ID, 소유자, 삭제 여부 검사 */
	boolean existsVisible(@Param("examId") UUID examId, @Param("userId") UUID userId);

	/** 1. 소유 시험을 학습 에이전트에서 추가했는지 조회, 없거나 숨긴 시험이면 null */
	Boolean findStudyAgent(@Param("examId") UUID examId, @Param("userId") UUID userId);

	/** 1. 새 계획에 연결할 수 있는 소유 시험인지 확인 */
	boolean existsUpcoming(@Param("examId") UUID examId, @Param("userId") UUID userId,
			@Param("today") LocalDate today);

	/** 1. 시험 본문과 생성·수정 시각 저장 */
	void insert(@Param("exam") Exam exam, @Param("userId") UUID userId, @Param("now") Instant now);

	/** 1. 숨기지 않은 소유 시험의 이름, 날짜, 수정 시각 갱신 (추가한 곳은 바꾸지 않음) */
	void update(@Param("exam") Exam exam, @Param("userId") UUID userId, @Param("now") Instant now);

	/** 1. 과목 연결 교체 전 기존 연결 삭제 */
	void deleteSubjectLinks(@Param("examId") UUID examId);

	/** 1. 검증한 과목 ID를 한 번에 삽입 */
	void insertSubjectLinks(@Param("exam") Exam exam, @Param("now") Instant now);

	/** 1. 소유 시험의 삭제 시각 기록 및 변경된 행 수 반환 */
	int hide(@Param("examId") UUID examId, @Param("userId") UUID userId, @Param("now") Instant now);

	/** 1. 계정 영구 삭제 시 모든 시험 행 제거 */
	void deleteAllOfUser(@Param("userId") UUID userId);
}
