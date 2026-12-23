package com.wuxiamate.exam.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.exam.dao.ExamDao;
import com.wuxiamate.exam.dto.Exam;
import com.wuxiamate.exam.dto.request.ExamSaveRequest;
import com.wuxiamate.exam.dto.response.ExamResponse;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.subject.dao.SubjectDao;
import com.wuxiamate.subject.dto.Subject;
import com.wuxiamate.user.dao.UserDao;

import lombok.RequiredArgsConstructor;

/** 시험과 과목 연결을 한 트랜잭션에서 관리 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExamServiceImpl implements ExamService {

	private final ExamDao examDao;
	private final SubjectDao subjectDao;
	private final UserDao userDao;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 시험 목록
	// ------------------------------------------------------------

	/** 1. 로그인 사용자의 표시 가능한 시험과 과목 ID를 조회하여 응답 구성 */
	@Override
	public List<ExamResponse> list(UUID userId) {
		return examDao.findAllVisible(userId).stream().map(ExamResponse::from).toList();
	}

	// ------------------------------------------------------------
	// 2. 시험 등록·수정·삭제
	// ------------------------------------------------------------

	/**
	 * 시험 등록
	 * 1. 사용자 행 잠금 후 날짜와 소유 과목 검증
	 * 2. 시험 및 과목 연결을 함께 저장
	 */
	@Transactional
	@Override
	public ExamResponse create(UUID userId, ExamSaveRequest body) {
		lockUser(userId);
		Exam exam = prepare(userId, UuidV7.next(), body, Boolean.TRUE.equals(body.studyAgent()));
		Instant now = appTime.now();
		examDao.insert(exam, userId, now);
		insertLinks(exam, now);
		return ExamResponse.from(exam);
	}

	/**
	 * 시험 정보와 연결 과목 수정
	 * 1. 사용자 행 잠금과 수정 대상 소유권 확인 (대상 없음 404 EXAM_NOT_FOUND)
	 * 2. 날짜와 소유 과목 검증 후 시험 갱신 및 기존 과목 연결 교체 (추가한 곳은 그대로 유지)
	 */
	@Transactional
	@Override
	public ExamResponse update(UUID userId, UUID examId, ExamSaveRequest body) {
		lockUser(userId);
		Boolean studyAgent = examDao.findStudyAgent(examId, userId);
		if (studyAgent == null) {
			throw new BusinessException(ErrorCode.EXAM_NOT_FOUND);
		}
		Exam exam = prepare(userId, examId, body, studyAgent);
		Instant now = appTime.now();
		examDao.update(exam, userId, now);
		examDao.deleteSubjectLinks(examId);
		insertLinks(exam, now);
		return ExamResponse.from(exam);
	}

	/**
	 * 시험 숨김 삭제
	 * 1. 사용자 행 잠금과 소유 시험의 삭제 시각 기록 (대상 없음 404 EXAM_NOT_FOUND)
	 * 2. 기존 시험 행과 연결된 계획·수련의 외래 키 유지
	 */
	@Transactional
	@Override
	public void delete(UUID userId, UUID examId) {
		lockUser(userId);
		if (examDao.hide(examId, userId, appTime.now()) == 0) {
			throw new BusinessException(ErrorCode.EXAM_NOT_FOUND);
		}
	}

	// ------------------------------------------------------------
	// 3. 시험 저장 공통 처리
	// ------------------------------------------------------------

	/**
	 * 시험 정보와 과목 연결 검증
	 * 1. MySQL DATE 저장 범위 확인 (오류 400 VALIDATION_FAILED)
	 * 2. 요청 과목 ID의 중복 제거 후 소유권 확인 (누락·다른 소유자 404 SUBJECT_NOT_FOUND)
	 */
	private Exam prepare(UUID userId, UUID examId, ExamSaveRequest body, boolean studyAgent) {
		int year = body.examDate().getYear();
		if (year < 1000 || year > 9999) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		List<UUID> subjectIds = body.subjectIds() == null ? List.of() : body.subjectIds().stream().distinct().toList();
		if (!subjectIds.isEmpty()) {
			var ownedIds = subjectDao.findOrdered(userId, "").stream()
					.map(Subject::getId)
					.collect(Collectors.toSet());
			if (!ownedIds.containsAll(subjectIds)) {
				throw new BusinessException(ErrorCode.SUBJECT_NOT_FOUND);
			}
		}
		return new Exam(examId, body.name(), body.examDate(), studyAgent, subjectIds);
	}

	/** 1. 선택한 과목이 있을 때 연결 행 삽입 */
	private void insertLinks(Exam exam, Instant now) {
		if (!exam.getSubjectIds().isEmpty()) {
			examDao.insertSubjectLinks(exam, now);
		}
	}

	/** 1. 시험 변경을 과목 변경 및 계정 삭제와 직렬화 (사용자 없음 404 USER_NOT_FOUND) */
	private void lockUser(UUID userId) {
		userDao.findByIdForUpdate(userId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}
}
