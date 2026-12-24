package com.wuxiamate.plan.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.exam.dao.ExamDao;
import com.wuxiamate.global.dto.VersionGuard;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.plan.dao.PlanDao;
import com.wuxiamate.plan.dao.PlanScheduleDao;
import com.wuxiamate.plan.dao.PlanSeriesDao;
import com.wuxiamate.plan.dto.Plan;
import com.wuxiamate.plan.dto.PlanSeries;
import com.wuxiamate.plan.dto.PlanTemplate;
import com.wuxiamate.plan.dto.PlanTrainingSummary;
import com.wuxiamate.plan.dto.PlanWrite;
import com.wuxiamate.plan.dto.request.PlanDetailsRequest;
import com.wuxiamate.plan.dto.request.PlanSaveRequest;
import com.wuxiamate.plan.dto.request.PlanSeriesSaveRequest;
import com.wuxiamate.plan.dto.response.PlanOverlapDetails;
import com.wuxiamate.plan.dto.response.PlanResponse;
import com.wuxiamate.plan.dto.response.PlanScheduleResponse;
import com.wuxiamate.plan.dto.response.PlanSeriesDeleteResponse;
import com.wuxiamate.plan.dto.response.PlanSeriesResponse;
import com.wuxiamate.plan.dto.response.PlanSeriesSaveResponse;
import com.wuxiamate.plan.enums.PlanRepeatType;
import com.wuxiamate.subject.dao.SubjectDao;
import com.wuxiamate.subject.service.SubjectService;
import com.wuxiamate.user.dao.UserDao;

import com.wuxiamate.studyagent.service.StudyProgress;

import lombok.RequiredArgsConstructor;

/** 사용자 단위 잠금으로 일정 겹침과 반복 계획의 일관성 보장 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlanServiceImpl implements PlanService {

	private static final int MINUTES_PER_DAY = 1440;
	private static final int MAX_REPEAT_DAYS = 365;
	private static final Instant MYSQL_MIN = Instant.parse("1000-01-01T00:00:00Z");
	private static final Instant MYSQL_END = Instant.parse("+10000-01-01T00:00:00Z");
	private final PlanDao planDao;
	private final StudyProgress studyProgress;
	private final PlanScheduleDao scheduleDao;
	private final PlanSeriesDao seriesDao;
	private final UserDao userDao;
	private final SubjectDao subjectDao;
	private final SubjectService subjectService;
	private final ExamDao examDao;
	private final AppTime appTime;

	@Override
	public PlanResponse next(UUID userId, Instant after) {
		return planDao.findNextUntrained(userId, after).map(PlanResponse::from).orElse(null);
	}

	// ------------------------------------------------------------
	// 1. 편집용 계획 조회
	// ------------------------------------------------------------

	/**
	 * 1. 한국 날짜 범위 검증 (잘못된 범위는 400 VALIDATION_FAILED)
	 * 2. 시작일 0시부터 종료일 다음 날 0시까지 겹치는 계획 조회
	 */
	@Override
	public List<PlanResponse> list(UUID userId, LocalDate from, LocalDate to) {
		var range = dateRange(from, to);
		return planDao.findRange(userId, range.from(), range.to())
				.stream().map(PlanResponse::from).toList();
	}

	/**
	 * 1. 한국 날짜에 걸친 소유 계획 조회
	 * 2. 확정 순공, 진행 중 여부, 밀림·삭제 가능 여부와 계획 없는 종료 수련 반환
	 */
	@Override
	public PlanScheduleResponse schedule(UUID userId, LocalDate from, LocalDate to) {
		var range = dateRange(from, to);
		LocalDate today = appTime.today();
		Instant dayStart = appTime.dayRange(today).from();
		var summaries = scheduleDao.summarizeTraining(userId, range.from(), range.to()).stream()
				.collect(Collectors.toMap(PlanTrainingSummary::planId, Function.identity()));
		var entries = planDao.findRange(userId, range.from(), range.to()).stream().map(plan -> {
			var summary = summaries.get(plan.id());
			return new PlanScheduleResponse.Entry(PlanResponse.from(plan),
					summary == null ? 0 : summary.actualFocusSeconds(), summary != null && summary.active(),
					plan.pushedBySessionId() != null, canDelete(plan, today, dayStart));
		}).toList();
		return new PlanScheduleResponse(entries, scheduleDao.findUnplanned(userId, range.from(), range.to()));
	}

	/** 1. 유효한 시작일·종료일을 저장 시각 범위로 변환 (오류 400 VALIDATION_FAILED) */
	private AppTime.DayRange dateRange(LocalDate from, LocalDate to) {
		checkDate(from);
		checkDate(to);
		if (to.isBefore(from)) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		return new AppTime.DayRange(appTime.dayRange(from).from(), appTime.dayRange(to).to());
	}

	/** 1. 소유 계획 반환 (다른 사용자·삭제된 계획은 404 PLAN_NOT_FOUND) */
	@Override
	public PlanResponse get(UUID userId, UUID id) {
		return PlanResponse.from(findPlan(userId, id));
	}

	/** 1. 소유 반복 규칙 반환 (대상 없음 404 PLAN_SERIES_NOT_FOUND) */
	@Override
	public PlanSeriesResponse getSeries(UUID userId, UUID id) {
		return PlanSeriesResponse.from(findSeries(userId, id));
	}

	// ------------------------------------------------------------
	// 2. 일반 계획과 반복 계획의 한 날짜 편집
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
		PlanTemplate template = prepare(userId, body.details(), null);
		var plan = schedule(UuidV7.next(), null, body.date(), template);
		checkOverlap(userId, plan);
		planDao.insertAll(userId, List.of(plan), appTime.now());
		if (body.study() != null) studyProgress.attach(plan.id(), body.study());
		return get(userId, plan.id());
	}

	/**
	 * 1. 사용자 잠금 후 계획 소유권·조회 버전 확인 (404 PLAN_NOT_FOUND, 409 CONCURRENT_MODIFICATION)
	 * 2. 자기 계획을 제외해 겹침 검사 후 저장, 반복 소속이면 해당 날짜만 분리
	 */
	@Transactional
	@Override
	public PlanResponse update(UUID userId, UUID id, PlanSaveRequest body) {
		lockUser(userId);
		Plan current = findPlan(userId, id);
		checkVersion(current.version(), body.version());
		checkDate(body.date());
		PlanTemplate template = prepare(userId, body.details(), current.examId());
		var plan = schedule(id, current.seriesId(), body.date(), template);
		checkOverlap(userId, plan);
		requireChanged(planDao.update(userId, plan, current.version(), current.seriesId() != null, appTime.now()));
		if (!current.title().equals(template.title()) || !current.startsAt().equals(plan.startsAt())
				|| !current.endsAt().equals(plan.endsAt()) || current.targetMinutes() != template.targetMinutes()
				|| !Objects.equals(current.subjectId(), template.subjectId()) || !Objects.equals(current.examId(), template.examId())
				|| current.colorKey() != template.colorKey()) {
			studyProgress.snapshot(id, "EDIT");
		}
		return get(userId, id);
	}

	/**
	 * 1. 사용자 잠금과 소유권·조회 버전 확인
	 * 2. 원래 날짜나 실제 일정이 지났거나 수련이 연결된 반복 계획은 409 PLAN_OCCURRENCE_PROTECTED
	 * 3. 숨김 삭제하고 반복의 명시적 삭제 표시를 남겨 이후 규칙 수정에서 보존
	 */
	@Transactional
	@Override
	public void delete(UUID userId, UUID id, int version) {
		lockUser(userId);
		Plan current = findPlan(userId, id);
		checkVersion(current.version(), version);
		boolean recurring = current.seriesId() != null;
		LocalDate today = appTime.today();
		if (!canDelete(current, today, appTime.dayRange(today).from())) {
			throw new BusinessException(ErrorCode.PLAN_OCCURRENCE_PROTECTED);
		}
		requireChanged(planDao.hide(userId, id, version, recurring, appTime.now()));
	}

	/** 1. 과거 또는 수련이 연결된 반복 계획인지 확인하여 삭제 가능 여부 반환 */
	private boolean canDelete(Plan plan, LocalDate today, Instant dayStart) {
		return plan.seriesId() == null
				|| (!plan.hasTraining() && !plan.occurrenceDate().isBefore(today) && !plan.startsAt().isBefore(dayStart));
	}

	/** 1. 겹치는 다른 계획이 있으면 이름과 시간을 포함해 409 PLAN_OVERLAP 반환 */
	private void checkOverlap(UUID userId, PlanWrite candidate) {
		planDao.findRange(userId, candidate.startsAt(), candidate.endsAt()).stream()
				.filter(plan -> !plan.id().equals(candidate.id()))
				.findFirst()
				.ifPresent(plan -> {
					throw new BusinessException(ErrorCode.PLAN_OVERLAP,
							new PlanOverlapDetails(plan.id(), plan.title(), plan.startsAt(), plan.endsAt()));
				});
	}

	// ------------------------------------------------------------
	// 3. 반복 규칙과 날짜별 계획의 일괄 저장
	// ------------------------------------------------------------

	/**
	 * 1. 사용자 잠금 후 반복 기간·요일·계획 입력 검증
	 * 2. 반복 규칙과 날짜별 계획을 함께 저장하고 충돌 날짜 반환
	 */
	@Transactional
	@Override
	public PlanSeriesSaveResponse createSeries(UUID userId, PlanSeriesSaveRequest body) {
		lockUser(userId);
		var series = prepareSeries(userId, UuidV7.next(), body.startsOn(), null, 0, body);
		Instant now = appTime.now();
		seriesDao.insert(userId, series, now);
		List<LocalDate> skipped = generate(userId, series, series.startsOn(), Map.of(), now);
		return new PlanSeriesSaveResponse(getSeries(userId, series.id()), skipped);
	}

	/**
	 * 1. 사용자 잠금 후 반복 규칙의 소유권과 버전 확인
	 * 2. 내일부터 생성된 날짜의 기존 행을 조회하고 규칙을 갱신
	 * 3. 분리·명시적 삭제·수련 연결 행을 보존하고 나머지 날짜 재생성
	 */
	@Transactional
	@Override
	public PlanSeriesSaveResponse updateSeries(UUID userId, UUID id, PlanSeriesSaveRequest body) {
		lockUser(userId);
		var current = findSeries(userId, id);
		checkVersion(current.version(), body.version());
		if (body.startsOn() != null && !body.startsOn().equals(current.startsOn())) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		var series = prepareSeries(userId, id, current.startsOn(), current.template().examId(), current.version(), body);
		LocalDate tomorrow = appTime.today().plusDays(1);
		LocalDate from = tomorrow.isAfter(series.startsOn()) ? tomorrow : series.startsOn();
		var existing = planDao.findOccurrences(userId, id, from).stream()
				.collect(Collectors.toMap(Plan::occurrenceDate, Function.identity()));
		Instant now = appTime.now();
		requireChanged(seriesDao.update(userId, series, now));
		List<LocalDate> skipped = generate(userId, series, from, existing, now);
		return new PlanSeriesSaveResponse(getSeries(userId, id), skipped);
	}

	/** 1. 선택한 회차와 오늘까지 보존하며 이후 반복을 한 트랜잭션에서 종료 */
	@Transactional
	@Override
	public PlanSeriesDeleteResponse deleteSeries(UUID userId, UUID id, UUID afterPlanId, int version) {
		lockUser(userId);
		var current = findSeries(userId, id);
		checkVersion(current.version(), version);
		Plan anchor = findPlan(userId, afterPlanId);
		if (!id.equals(anchor.seriesId())) throw new BusinessException(ErrorCode.PLAN_NOT_FOUND);
		LocalDate today = appTime.today();
		LocalDate anchorDate = appTime.dateAt(anchor.startsAt());
		LocalDate from = (anchorDate.isAfter(today) ? anchorDate : today).plusDays(1);
		Instant midnight = appTime.dayRange(from).from();
		Instant now = appTime.now();
		requireChanged(seriesDao.hide(userId, id, version, now));
		List<UUID> deleted = new ArrayList<>();
		for (Plan plan : planDao.findOccurrences(userId, id, from)) {
			if (plan.deletedAt() == null && !protectedOccurrence(plan) && !plan.startsAt().isBefore(midnight)) {
				requireChanged(planDao.hide(userId, plan.id(), plan.version(), false, now));
				deleted.add(plan.id());
			}
		}
		return new PlanSeriesDeleteResponse(List.copyOf(deleted));
	}

	/**
	 * 1. 시작일과 종료일의 순서 및 최대 기간 확인
	 * 2. 매일 반복은 요일 없이, 매주 반복은 선택한 요일을 정렬해 저장
	 * 3. 기간이나 요일이 잘못되면 400 VALIDATION_FAILED
	 */
	private PlanSeries prepareSeries(UUID userId, UUID id, LocalDate startsOn, UUID currentExamId, int version,
			PlanSeriesSaveRequest body) {
		checkDate(startsOn);
		checkDate(body.endsOn());
		if (body.endsOn().isBefore(startsOn) || body.endsOn().isAfter(startsOn.plusDays(MAX_REPEAT_DAYS))) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		var weekdays = body.weekdays() == null ? List.<Integer>of() : body.weekdays().stream().distinct().sorted().toList();
		if ((body.repeatType() == PlanRepeatType.DAILY) != weekdays.isEmpty()) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		return new PlanSeries(id, prepare(userId, body.details(), currentExamId), body.repeatType(),
				weekdays.isEmpty() ? null : weekdays.toString(), startsOn, body.endsOn(), version, null, null);
	}

	/**
	 * 1. 보존 대상과 선택하지 않은 요일을 건너뛰고 생성 후보 계산
	 * 2. 교체 가능한 기존 행을 제외한 계획과 시작 순서대로 비교해 겹친 날짜만 건너뜀
	 * 3. 날짜별 행을 생성·갱신하고 규칙에서 빠진 교체 가능 행을 숨김
	 */
	private List<LocalDate> generate(UUID userId, PlanSeries series, LocalDate from, Map<LocalDate, Plan> existing,
			Instant now) {
		var weekdays = series.weekdays();
		List<PlanWrite> candidates = from.isAfter(series.endsOn()) ? List.of()
				: from.datesUntil(series.endsOn().plusDays(1))
						.filter(date -> weekdays.isEmpty() || weekdays.contains(date.getDayOfWeek().getValue()))
						.filter(date -> !protectedOccurrence(existing.get(date)))
						.map(date -> {
							Plan old = existing.get(date);
							return schedule(old == null ? UuidV7.next() : old.id(), series.id(), date, series.template());
						})
						.toList();
		var replaceable = existing.values().stream().filter(plan -> !protectedOccurrence(plan)).toList();
		var replaceableIds = replaceable.stream().map(Plan::id).collect(Collectors.toSet());
		List<Plan> occupied = candidates.isEmpty() ? List.of()
				: planDao.findRange(userId, candidates.getFirst().startsAt(), candidates.getLast().endsAt())
						.stream().filter(plan -> !replaceableIds.contains(plan.id())).toList();
		var skipped = new ArrayList<LocalDate>();
		var additions = new ArrayList<PlanWrite>();
		var accepted = new HashSet<LocalDate>();
		int index = 0;
		Instant reservedUntil = Instant.MIN;
		for (PlanWrite candidate : candidates) {
			while (index < occupied.size() && !occupied.get(index).endsAt().isAfter(candidate.startsAt())) index++;
			if (candidate.startsAt().isBefore(reservedUntil)
					|| (index < occupied.size() && occupied.get(index).startsAt().isBefore(candidate.endsAt()))) {
				skipped.add(candidate.occurrenceDate());
				continue;
			}
			var previous = existing.get(candidate.occurrenceDate());
			if (previous == null) {
				additions.add(candidate);
			} else {
				requireChanged(planDao.update(userId, candidate, previous.version(), false, now));
			}
			accepted.add(candidate.occurrenceDate());
			reservedUntil = candidate.endsAt();
		}
		for (Plan previous : replaceable) {
			if (previous.deletedAt() == null && !accepted.contains(previous.occurrenceDate())) {
				requireChanged(planDao.hide(userId, previous.id(), previous.version(), false, now));
			}
		}
		if (!additions.isEmpty()) planDao.insertAll(userId, additions, now);
		return List.copyOf(skipped);
	}

	/** 1. 따로 고친 날, 명시적으로 지운 날, 수련을 시작한 날은 반복 수정 시 유지 */
	private boolean protectedOccurrence(Plan plan) {
		return plan != null && (plan.detached() || plan.hasTraining());
	}

	// ------------------------------------------------------------
	// 4. 공통 입력 검증과 시간 변환
	// ------------------------------------------------------------

	/**
	 * 1. 종료 시각 00:00은 다음 날 자정으로 계산, 분 단위 시각과 길이 검증 (오류 400 VALIDATION_FAILED)
	 * 2. 새로 고른 시험은 오늘 이후의 소유 시험인지 확인 (실패 404 EXAM_NOT_FOUND)
	 * 3. 소유 과목을 검증하거나 이름으로 선택·즉석 추가
	 */
	private PlanTemplate prepare(UUID userId, PlanDetailsRequest body, UUID currentExamId) {
		int start = body.startTime().toSecondOfDay() / 60;
		int end = body.endTime().toSecondOfDay() / 60;
		int duration = end == 0 ? MINUTES_PER_DAY - start : Math.floorMod(end - start, MINUTES_PER_DAY);
		if (!body.startTime().equals(body.startTime().truncatedTo(ChronoUnit.MINUTES))
				|| !body.endTime().equals(body.endTime().truncatedTo(ChronoUnit.MINUTES))
				|| duration < body.targetMinutes()) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		UUID examId = body.examId();
		if (examId != null && !Objects.equals(examId, currentExamId)
				&& !examDao.existsUpcoming(examId, userId, appTime.today())) {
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
	private PlanWrite schedule(UUID id, UUID seriesId, LocalDate date, PlanTemplate template) {
		int endMinute = template.startMinute() + template.durationMinutes();
		Instant start = appTime.atTime(date, LocalTime.MIDNIGHT.plusMinutes(template.startMinute()));
		Instant end = appTime.atTime(date.plusDays(endMinute / MINUTES_PER_DAY), LocalTime.MIDNIGHT.plusMinutes(endMinute));
		long minutes = Duration.between(start, end).toMinutes();
		if (start.isBefore(MYSQL_MIN) || !end.isBefore(MYSQL_END)
				|| minutes < template.targetMinutes() || end.isAfter(start.plus(Duration.ofDays(1)))) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		return new PlanWrite(id, seriesId, seriesId == null ? null : date, template, start, end);
	}

	/** 1. 사용자 행을 잠가 모든 계획 쓰기와 계정 삭제를 직렬화 */
	private void lockUser(UUID userId) {
		userDao.findByIdForUpdate(userId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}

	/** 1. 소유자가 읽을 수 있는 계획 반환 (없으면 404 PLAN_NOT_FOUND) */
	private Plan findPlan(UUID userId, UUID id) {
		return planDao.findVisible(userId, id).orElseThrow(() -> new BusinessException(ErrorCode.PLAN_NOT_FOUND));
	}

	/** 1. 소유자가 읽을 수 있는 반복 규칙 반환 (없으면 404 PLAN_SERIES_NOT_FOUND) */
	private PlanSeries findSeries(UUID userId, UUID id) {
		return seriesDao.findVisible(userId, id).orElseThrow(() -> new BusinessException(ErrorCode.PLAN_SERIES_NOT_FOUND));
	}

	/** 1. DB 범위 밖의 날짜 입력이면 400 VALIDATION_FAILED */
	private void checkDate(LocalDate date) {
		if (date == null || date.getYear() < 1000 || date.getYear() > 9999) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
	}

	/** 1. 버전 누락·음수는 400, 오래된 버전은 409 CONCURRENT_MODIFICATION */
	private void checkVersion(int current, Integer requested) {
		if (requested == null || requested < 0) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		VersionGuard.check(current, requested);
	}

	/** 1. 쓰기 시점에 행이 먼저 바뀌었으면 409 CONCURRENT_MODIFICATION */
	private void requireChanged(int rows) {
		if (rows != 1) throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
	}
}
