package com.wuxiamate.plan.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.exam.dao.ExamDao;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.plan.dao.PlanDao;
import com.wuxiamate.plan.dto.Plan;
import com.wuxiamate.plan.dto.PlanTemplate;
import com.wuxiamate.plan.dto.PlanWrite;
import com.wuxiamate.plan.dto.request.PlanDetailsRequest;
import com.wuxiamate.plan.dto.request.PlanSaveRequest;
import com.wuxiamate.plan.dto.response.PlanOverlapDetails;
import com.wuxiamate.plan.dto.response.PlanResponse;
import com.wuxiamate.studyagent.service.StudyProgress;
import com.wuxiamate.subject.dao.SubjectDao;
import com.wuxiamate.subject.service.SubjectService;
import com.wuxiamate.user.dao.UserDao;

import lombok.RequiredArgsConstructor;

/** 사용자 단위 잠금으로 계획 겹침 검사와 저장을 함께 처리 */
@Service
@RequiredArgsConstructor
public class PlanServiceImpl implements PlanService {

	private static final int MINUTES_PER_DAY = 1440;
	private static final Instant MYSQL_MIN = Instant.parse("1000-01-01T00:00:00Z");
	private static final Instant MYSQL_END = Instant.parse("+10000-01-01T00:00:00Z");

	private final PlanDao planDao;
	private final StudyProgress studyProgress;
	private final UserDao userDao;
	private final SubjectDao subjectDao;
	private final SubjectService subjectService;
	private final ExamDao examDao;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 계획 등록
	// ------------------------------------------------------------

	/**
	 * 1. 사용자 잠금, 입력 및 연결 과목·시험 소유권 확인
	 * 2. 다른 계획과 겹치면 409 PLAN_OVERLAP, 저장하면 생성된 계획 반환
	 */
	@Transactional
	@Override
	public PlanResponse create(UUID userId, PlanSaveRequest body) {
		lockUser(userId);
		checkDate(body.date());
		PlanTemplate template = prepare(userId, body.details());
		var plan = schedule(UuidV7.next(), body.date(), template);
		checkOverlap(userId, plan);
		planDao.insert(userId, plan, appTime.now());
		if (body.study() != null) studyProgress.attach(plan.id(), body.study());
		return PlanResponse.from(findPlan(userId, plan.id()));
	}

	/** 1. 겹치는 계획이 있으면 이름과 시간을 포함해 409 PLAN_OVERLAP 반환 */
	private void checkOverlap(UUID userId, PlanWrite candidate) {
		planDao.findRange(userId, candidate.startsAt(), candidate.endsAt()).stream()
				.findFirst()
				.ifPresent(plan -> {
					throw new BusinessException(ErrorCode.PLAN_OVERLAP,
							new PlanOverlapDetails(plan.id(), plan.title(), plan.startsAt(), plan.endsAt()));
				});
	}

	// ------------------------------------------------------------
	// 2. 입력 검증과 시간 변환
	// ------------------------------------------------------------

	/**
	 * 1. 종료 시각 00:00은 다음 날 자정으로 계산, 분 단위 시각과 길이 검증 (오류 400 VALIDATION_FAILED)
	 * 2. 고른 시험은 오늘 이후의 소유 시험인지 확인 (실패 404 EXAM_NOT_FOUND)
	 * 3. 소유 과목을 검증하거나 이름으로 선택·즉석 추가
	 */
	private PlanTemplate prepare(UUID userId, PlanDetailsRequest body) {
		int start = body.startTime().toSecondOfDay() / 60;
		int end = body.endTime().toSecondOfDay() / 60;
		int duration = end == 0 ? MINUTES_PER_DAY - start : Math.floorMod(end - start, MINUTES_PER_DAY);
		if (!body.startTime().equals(body.startTime().truncatedTo(ChronoUnit.MINUTES))
				|| !body.endTime().equals(body.endTime().truncatedTo(ChronoUnit.MINUTES))
				|| duration < body.targetMinutes()) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		UUID examId = body.examId();
		if (examId != null && !examDao.existsUpcoming(examId, userId, appTime.today())) {
			throw new BusinessException(ErrorCode.EXAM_NOT_FOUND);
		}
		UUID subjectId = resolveSubject(userId, body);
		return new PlanTemplate(body.title(), subjectId, examId, body.colorKey(), start, duration, body.targetMinutes());
	}

	/**
	 * 1. 과목 ID와 새 이름의 동시 입력은 400 VALIDATION_FAILED
	 * 2. 선택한 ID의 소유권 확인 (실패 404 SUBJECT_NOT_FOUND) 또는 기존 과목 서비스 호출
	 */
	private UUID resolveSubject(UUID userId, PlanDetailsRequest body) {
		UUID subjectId = body.subjectId();
		if (subjectId != null) {
			if (body.subjectName() != null) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
			subjectDao.findByIdAndUserId(subjectId, userId)
					.orElseThrow(() -> new BusinessException(ErrorCode.SUBJECT_NOT_FOUND));
		} else if (body.subjectName() != null) {
			return subjectService.resolve(userId, body.subjectName()).id();
		}
		return subjectId;
	}

	/**
	 * 1. 자정을 넘는 종료 시각은 다음 날로 계산하고 두 시각을 UTC로 변환
	 * 2. DB 허용 범위와 실제 구간 길이 검사 (오류 400 VALIDATION_FAILED)
	 */
	private PlanWrite schedule(UUID id, LocalDate date, PlanTemplate template) {
		int endMinute = template.startMinute() + template.durationMinutes();
		Instant start = appTime.atTime(date, LocalTime.MIDNIGHT.plusMinutes(template.startMinute()));
		Instant end = appTime.atTime(date.plusDays(endMinute / MINUTES_PER_DAY), LocalTime.MIDNIGHT.plusMinutes(endMinute));
		long minutes = Duration.between(start, end).toMinutes();
		if (start.isBefore(MYSQL_MIN) || !end.isBefore(MYSQL_END)
				|| minutes < template.targetMinutes() || end.isAfter(start.plus(Duration.ofDays(1)))) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		return new PlanWrite(id, template, start, end);
	}

	/** 1. 사용자 행을 잠가 모든 계획 쓰기와 계정 삭제를 직렬화 */
	private void lockUser(UUID userId) {
		userDao.findByIdForUpdate(userId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}

	/** 1. 소유자가 읽을 수 있는 계획 반환 (없으면 404 PLAN_NOT_FOUND) */
	private Plan findPlan(UUID userId, UUID id) {
		return planDao.findVisible(userId, id).orElseThrow(() -> new BusinessException(ErrorCode.PLAN_NOT_FOUND));
	}

	/** 1. DB 범위 밖의 날짜 입력이면 400 VALIDATION_FAILED */
	private void checkDate(LocalDate date) {
		if (date == null || date.getYear() < 1000 || date.getYear() > 9999) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
	}
}
