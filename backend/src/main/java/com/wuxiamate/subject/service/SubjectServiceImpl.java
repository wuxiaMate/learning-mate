package com.wuxiamate.subject.service;

import static com.wuxiamate.global.validation.InputLimits.SUBJECT_NAME_MAX;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ConstraintViolations;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.subject.dao.SubjectDao;
import com.wuxiamate.subject.dto.response.SubjectResponse;
import com.wuxiamate.subject.dto.Subject;
import com.wuxiamate.subject.enums.SubjectColor;
import com.wuxiamate.user.dao.UserDao;

import lombok.RequiredArgsConstructor;

/** 사용자별 과목 조회, 선택 및 변경 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubjectServiceImpl implements SubjectService {

	private static final int MAX_SUBJECTS = 1_000;
	private static final String FREE_TRAINING = "자유 수련";
	private final SubjectDao subjectDao;
	private final UserDao userDao;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 과목 조회 및 선택
	// ------------------------------------------------------------

	/**
	 * 내 과목 목록 반환
	 * 1. 검색어의 앞뒤 공백을 제거하고 입력 길이 검사 (40자 초과 400 VALIDATION_FAILED)
	 * 2. 사용자 과목을 이름 검색 조건과 저장 순서에 맞춰 조회
	 * 3. 목록 응답으로 변환 (과목이 없으면 빈 목록)
	 */
	@Override
	public List<SubjectResponse> list(UUID userId, String query) {
		String term = query.strip();
		if (term.codePointCount(0, term.length()) > SUBJECT_NAME_MAX) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		return subjectDao.findOrdered(userId, term).stream()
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
	@Override
	public SubjectResponse resolve(UUID userId, String name) {
		validateSubjectName(name);
		lockUser(userId);
		return subjectDao.findByUserIdAndName(userId, name)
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
	@Override
	public SubjectResponse create(UUID userId, String name, SubjectColor colorKey) {
		validateSubjectName(name);
		lockUser(userId);
		if (subjectDao.findByUserIdAndName(userId, name).isPresent()) {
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
		if (subjectDao.countByUserId(userId) >= MAX_SUBJECTS) {
			throw new BusinessException(ErrorCode.SUBJECT_LIMIT);
		}
		Subject subject = Subject.create(userId, name, colorKey, subjectDao.nextSortOrder(userId), appTime.now());
		try {
			subjectDao.insert(subject);
		} catch (DuplicateKeyException ex) {
			if (!isNameConflict(ex)) {
				throw ex;
			}
			if (reuseExisting) {
				Optional<Subject> existing = subjectDao.findByUserIdAndName(userId, name);
				return existing.map(SubjectResponse::from).orElseThrow(() -> ex);
			}
			throw new BusinessException(ErrorCode.SUBJECT_NAME_TAKEN);
		}
		return SubjectResponse.from(subject);
	}

	/**
	 * 과목 표시 정보와 목록 위치 변경
	 * 1. 사용자 행 잠금과 소유 과목 확인 (대상이 없으면 404 SUBJECT_NOT_FOUND)
	 * 2. 요청 위치 검증 (범위 초과 400 VALIDATION_FAILED)
	 * 3. 대상 과목을 요청 위치로 옮기고 목록 순서와 이름·색상 저장 (이름 중복 409 SUBJECT_NAME_TAKEN)
	 */
	@Transactional
	@Override
	public SubjectResponse update(UUID userId, UUID subjectId, String name, SubjectColor colorKey, int position) {
		validateSubjectName(name);
		lockUser(userId);
		List<Subject> ordered = new ArrayList<>(subjectDao.findOrdered(userId, ""));
		Subject subject = ordered.stream().filter(item -> item.getId().equals(subjectId)).findFirst()
				.orElseThrow(() -> new BusinessException(ErrorCode.SUBJECT_NOT_FOUND));
		if (position < 1 || position > ordered.size()) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		boolean revised = !subject.getName().equals(name) || subject.getColorKey() != colorKey;
		int target = position - 1;
		boolean reordered = ordered.get(target) != subject;
		subject.revise(name, colorKey);
		if (reordered) {
			ordered.remove(subject);
			ordered.add(target, subject);
		}
		try {
			persistChanges(ordered, subject, revised, reordered);
		} catch (DuplicateKeyException ex) {
			if (isNameConflict(ex)) {
				throw new BusinessException(ErrorCode.SUBJECT_NAME_TAKEN);
			}
			throw ex;
		}
		return SubjectResponse.from(subject);
	}

	private void persistChanges(List<Subject> ordered, Subject subject, boolean revised, boolean reordered) {
		Instant now = appTime.now();
		for (int index = 0; index < ordered.size(); index++) {
			Subject item = ordered.get(index);
			if (reordered && item.getSortOrder() != index) {
				item.moveTo(index);
				subjectDao.update(item, now);
			} else if (item == subject && revised) {
				subjectDao.update(item, now);
			}
		}
	}

	private boolean isNameConflict(DuplicateKeyException exception) {
		return "uk_subjects_user_name".equals(ConstraintViolations.nameOf(exception));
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
	@Override
	public void delete(UUID userId, UUID subjectId) {
		lockUser(userId);
		if (subjectDao.deleteByIdAndUserId(subjectId, userId) == 0) {
			throw new BusinessException(ErrorCode.SUBJECT_NOT_FOUND);
		}
	}

	/**
	 * 한 사용자의 과목 쓰기 작업을 직렬화
	 * 1. 현재 사용자 행의 쓰기 잠금 획득 (대상이 없으면 404 USER_NOT_FOUND)
	 */
	private void lockUser(UUID userId) {
		userDao.findByIdForUpdate(userId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}
}
