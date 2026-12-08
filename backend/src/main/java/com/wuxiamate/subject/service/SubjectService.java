package com.wuxiamate.subject.service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ConstraintViolations;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.subject.dto.response.SubjectResponse;
import com.wuxiamate.subject.entity.Subject;
import com.wuxiamate.subject.enums.SubjectColor;
import com.wuxiamate.subject.repository.SubjectRepository;
import com.wuxiamate.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/** 사용자별 과목 조회, 선택 및 변경 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubjectService {

	private static final int MAX_SUBJECTS = 1_000;
	private static final String FREE_TRAINING = "자유 수련";
	private final SubjectRepository subjectRepository;
	private final UserRepository userRepository;

	// ------------------------------------------------------------
	// 1. 과목 조회 및 선택
	// ------------------------------------------------------------

	/**
	 * 내 과목 목록 반환
	 * 1. 사용자별 과목을 저장된 순서로 조회
	 * 2. 목록 응답으로 변환 (과목이 없으면 빈 목록)
	 */
	public List<SubjectResponse> list(UUID userId) {
		return subjectRepository.findAllByUserIdOrderBySortOrderAscIdAsc(userId).stream()
				.map(SubjectResponse::from)
				.toList();
	}

	/**
	 * 이름으로 과목을 선택하거나 즉석 추가
	 * 1. 사용자 행 잠금 후 같은 이름의 기존 과목 반환
	 * 2. 없는 이름은 청록색으로 목록 끝에 추가 (한도 도달 422 SUBJECT_LIMIT)
	 * 3. 사용자별 이름 제약으로 동시 등록을 막고 최종 과목 반환
	 */
	@Transactional
	public SubjectResponse resolve(UUID userId, String name) {
		validateSubjectName(name);
		lockUser(userId);
		return subjectRepository.findByUserIdAndName(userId, name)
				.map(SubjectResponse::from)
				.orElseGet(() -> append(userId, name, SubjectColor.PINE, true));
	}

	// ------------------------------------------------------------
	// 2. 과목 관리에서 추가·수정·삭제
	// ------------------------------------------------------------

	/**
	 * 과목 관리에서 과목 추가
	 * 1. 사용자 행 잠금 후 기존 이름 검사 (이름 중복 409 SUBJECT_NAME_TAKEN)
	 * 2. 색상을 지정해 목록 마지막에 저장 (한도 도달 422 SUBJECT_LIMIT)
	 */
	@Transactional
	public SubjectResponse create(UUID userId, String name, SubjectColor colorKey) {
		validateSubjectName(name);
		lockUser(userId);
		if (subjectRepository.findByUserIdAndName(userId, name).isPresent()) {
			throw new BusinessException(ErrorCode.SUBJECT_NAME_TAKEN);
		}
		return append(userId, name, colorKey, false);
	}

	/**
	 * 과목을 목록 끝에 저장
	 * 1. 사용자의 과목 수와 다음 정렬 순서 확인
	 * 2. 삽입 충돌 시 즉석 추가는 기존 과목 사용, 직접 추가는 409 SUBJECT_NAME_TAKEN
	 */
	private SubjectResponse append(UUID userId, String name, SubjectColor colorKey, boolean reuseExisting) {
		if (subjectRepository.countByUserId(userId) >= MAX_SUBJECTS) {
			throw new BusinessException(ErrorCode.SUBJECT_LIMIT);
		}
		int inserted = subjectRepository.insertIfMissing(userId, name, colorKey.name(),
				subjectRepository.nextSortOrder(userId));
		if (inserted == 0 && !reuseExisting) {
			throw new BusinessException(ErrorCode.SUBJECT_NAME_TAKEN);
		}
		return subjectRepository.findByUserIdAndName(userId, name).map(SubjectResponse::from).orElseThrow();
	}

	/**
	 * 과목 표시 정보와 목록 위치 변경
	 * 1. 사용자 행 잠금과 소유 과목 확인 (대상이 없으면 404 SUBJECT_NOT_FOUND)
	 * 2. 요청 위치 검증 (범위 초과 400 VALIDATION_FAILED)
	 * 3. 대상 과목을 요청 위치로 옮기고 목록 순서와 이름·색상 저장 (이름 중복 409 SUBJECT_NAME_TAKEN)
	 */
	@Transactional
	public SubjectResponse update(UUID userId, UUID subjectId, String name, SubjectColor colorKey, int position) {
		validateSubjectName(name);
		lockUser(userId);
		List<Subject> ordered = new ArrayList<>(subjectRepository.findAllByUserIdOrderBySortOrderAscIdAsc(userId));
		Subject subject = ordered.stream().filter(item -> item.getId().equals(subjectId)).findFirst()
				.orElseThrow(() -> new BusinessException(ErrorCode.SUBJECT_NOT_FOUND));
		if (position < 1 || position > ordered.size()) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		subject.revise(name, colorKey);
		int target = position - 1;
		if (ordered.get(target) != subject) {
			ordered.remove(subject);
			ordered.add(target, subject);
			for (int index = 0; index < ordered.size(); index++) {
				ordered.get(index).moveTo(index);
			}
		}
		try {
			subjectRepository.flush();
		} catch (DataIntegrityViolationException ex) {
			if ("uk_subjects_user_name".equals(ConstraintViolations.nameOf(ex))) {
				throw new BusinessException(ErrorCode.SUBJECT_NAME_TAKEN);
			}
			throw ex;
		}
		return SubjectResponse.from(subject);
	}

	/**
	 * 자유 수련 표기의 과목 등록 방지
	 * 1. 과목 미지정에 쓰는 이름이면 400 VALIDATION_FAILED 반환
	 */
	private void validateSubjectName(String name) {
		if (FREE_TRAINING.equals(name)) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
	}

	/**
	 * 과목 완전 삭제
	 * 1. 사용자 행 잠금과 소유권 검사 (대상이 없으면 404 SUBJECT_NOT_FOUND)
	 * 2. 과목 행 삭제, DB 외래 키로 시험 연결 삭제 및 계획·수련 참조 해제
	 */
	@Transactional
	public void delete(UUID userId, UUID subjectId) {
		lockUser(userId);
		Subject subject = subjectRepository.findByIdAndUserId(subjectId, userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SUBJECT_NOT_FOUND));
		subjectRepository.delete(subject);
	}

	/**
	 * 한 사용자의 과목 쓰기 작업을 직렬화
	 * 1. 현재 사용자 행의 쓰기 잠금 획득 (대상이 없으면 404 USER_NOT_FOUND)
	 */
	private void lockUser(UUID userId) {
		userRepository.findByIdForUpdate(userId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}
}
