package com.wuxiamate.studyagent.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.plan.dao.PlanDao;
import com.wuxiamate.plan.dto.request.PlanDetailsRequest;
import com.wuxiamate.plan.dto.request.PlanSaveRequest;
import com.wuxiamate.plan.service.PlanService;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Subject;
import com.wuxiamate.studyagent.dto.CurriculumDraft;
import com.wuxiamate.studyagent.dto.CurriculumResponse.Item;
import com.wuxiamate.studyagent.service.StudyRoadmap.Unit;
import com.wuxiamate.user.dao.UserDao;

import lombok.RequiredArgsConstructor;

/** 사용자가 미리보기에서 고친 커리큘럼의 재계산과 일괄 저장. AI를 쓰지 않는다. */
@Service
@RequiredArgsConstructor
public class CurriculumDraftService {

	private static final int MINUTES_PER_DAY = 1440;

	private final StudyProgress studyProgress;
	private final LectureService lectureService;
	private final PlanService planService;
	private final PlanDao planDao;
	private final UserDao userDao;
	private final AppTime appTime;
	private final JdbcTemplate jdbcTemplate;
	private final TransactionTemplate transactionTemplate;

	/** 담은 계획 수 */
	public record Saved(int count) {
	}

	/** 겹친 계획: 고치는 계획의 slotId와 상대 계획의 이름·시간 (planId가 없으면 같은 커리큘럼의 계획) */
	public record Overlap(String slotId, UUID planId, String title, Instant startsAt, Instant endsAt) {
	}

	private record Period(CurriculumDraft.Item item, Instant start, Instant end) {
	}

	// ------------------------------------------------------------
	// 1. 재계산
	// ------------------------------------------------------------

	/** 1. 고친 날짜·시각·항목·강의 여부로 시간 배분과 이어 볼 구간을 다시 계산 (잘못된 항목 400) */
	public List<Item> recalculate(UUID userId, CurriculumDraft draft) {
		if (draft.stage() == null) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		var history = studyProgress.history(userId, draft.stage());
		var units = StudyRoadmap.units(history.subjects(), draft.studyMode());
		units.put("review", StudyRoadmap.WEEK_REVIEW);
		units.put("general", new Unit("general", "none", "지난 과제"));
		var latestTitles = history.entries().stream().filter(entry -> draft.studyMode().equals(entry.mode()))
				.collect(Collectors.toMap(StudyProgress.Entry::unitKey, entry -> entry.current().title(), (first, old) -> first));
		var seen = new HashSet<String>();
		var tasks = draft.items().stream().map(item -> {
			Unit unit = item.unitKey() == null ? null : units.get(item.unitKey());
			if (unit == null || !seen.add(item.slotId())) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
			return new CurriculumPlanner.Task(item.slotId(), item.date(), item.time(), minutes(item), unit,
					activity(draft, item, unit), null, item.resumeMinutes(), latestTitles.get(unit.key()), item.lecture());
		}).toList();
		return planner(userId, draft, history.subjects(), history.entries()).plan(tasks);
	}

	private CurriculumPlanner planner(UUID userId, CurriculumDraft draft, List<Subject> subjects,
			List<StudyProgress.Entry> entries) {
		return new CurriculumPlanner(subjects, draft.studyMode(), draft.stage() == 1,
				lectureService.shelves(userId, subjects, entries));
	}

	/** 1. 복습·이어 하기는 유지하고 나머지는 공부방법에 맞춤 (강의 여부는 배치할 때 결정) */
	private static String activity(CurriculumDraft draft, CurriculumDraft.Item item, Unit unit) {
		if ("review".equals(unit.key()) || StudyRoadmap.REVIEW.equals(item.activity())) return StudyRoadmap.REVIEW;
		if (StudyRoadmap.RESUME.equals(item.activity()) && item.resumeMinutes() > 0) return StudyRoadmap.RESUME;
		return "모의고사".equals(draft.studyMode()) ? StudyRoadmap.MOCK : StudyRoadmap.STUDY;
	}

	/** 1. 시작부터 종료까지의 분, 종료가 이르면 다음 날로 계산 (같은 시각은 400) */
	private static int minutes(CurriculumDraft.Item item) {
		int minutes = Math.floorMod((item.end().toSecondOfDay() - item.time().toSecondOfDay()) / 60, MINUTES_PER_DAY);
		if (minutes == 0) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		return minutes;
	}

	// ------------------------------------------------------------
	// 2. 완료
	// ------------------------------------------------------------

	/**
	 * 커리큘럼 저장
	 * 1. 강의와 시간 배분은 화면의 값을 믿지 않고 서버에서 다시 계산
	 * 2. 사용자를 잠그고 같은 요청이 이미 저장됐으면 처음 결과 반환
	 * 3. 기존 일정이나 서로 겹치는 계획이 있으면 409 PLAN_OVERLAP과 전체 목록
	 * 4. 계획·학습 이력·안내 문구·강의 구간을 한 트랜잭션으로 저장 (하나라도 실패하면 모두 취소)
	 */
	public Saved save(UUID userId, CurriculumDraft draft) {
		if (draft.requestId() == null || draft.items().stream().anyMatch(i -> i.title() == null || i.colorKey() == null)) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		Map<String, Item> planned = draft.stage() == null ? Map.of() : recalculate(userId, draft).stream()
				.collect(Collectors.toMap(Item::slotId, item -> item));
		return transactionTemplate.execute(status -> {
			userDao.findByIdForUpdate(userId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
			var saved = jdbcTemplate.queryForList("""
					SELECT plan_count FROM study_curriculum_saves WHERE user_id=? AND request_id=?
					""", Integer.class, userId.toString(), draft.requestId().toString());
			if (!saved.isEmpty()) return new Saved(saved.getFirst());
			var overlaps = overlaps(userId, draft.items());
			if (!overlaps.isEmpty()) throw new BusinessException(ErrorCode.PLAN_OVERLAP, overlaps);
			draft.items().forEach(item -> insert(userId, draft, item, planned.get(item.slotId())));
			jdbcTemplate.update("""
					INSERT INTO study_curriculum_saves(user_id, request_id, plan_count, created_at) VALUES (?, ?, ?, ?)
					""", userId.toString(), draft.requestId().toString(), draft.items().size(),
					StudyMethodService.utc(appTime.now()));
			return new Saved(draft.items().size());
		});
	}

	private void insert(UUID userId, CurriculumDraft draft, CurriculumDraft.Item item, Item planned) {
		var details = new PlanDetailsRequest(item.title().strip(), null, draft.subjectName(), draft.examId(),
				item.colorKey(), item.time(), item.end(), minutes(item));
		var origin = planned == null ? null : new StudyProgress.Origin(draft.stage(), draft.studyMode(),
				planned.unitKey(), planned.detail());
		var plan = planService.create(userId, new PlanSaveRequest(item.date(), details, null, origin));
		if (planned == null) return;
		boolean matches = item.todo() != null && item.todo().size() == planned.blocks().size()
				&& item.todo().stream().noneMatch(String::isBlank);
		studyProgress.attachGuide(plan.id(), new StudyProgress.Guide(planned.activity(),
				Objects.requireNonNullElse(item.focus(), planned.focus()), matches ? item.todo() : planned.todo(),
				Objects.requireNonNullElse(item.check(), planned.check()), planned.blocks(), planned.references()),
				planned.lecture());
	}

	/** 1. 기존 일정과 겹치는 계획, 커리큘럼 안에서 서로 겹치는 계획을 모두 모음 */
	private List<Overlap> overlaps(UUID userId, List<CurriculumDraft.Item> items) {
		var found = new ArrayList<Overlap>();
		var periods = items.stream().map(item -> {
			var start = appTime.atTime(item.date(), item.time());
			return new Period(item, start, start.plus(Duration.ofMinutes(minutes(item))));
		}).sorted(Comparator.comparing(Period::start)).toList();
		Period previous = null;
		for (Period period : periods) {
			planDao.findRange(userId, period.start(), period.end()).forEach(plan -> found.add(new Overlap(
					period.item().slotId(), plan.id(), plan.title(), plan.startsAt(), plan.endsAt())));
			if (previous != null && period.start().isBefore(previous.end())) {
				found.add(new Overlap(period.item().slotId(), null, previous.item().title(), previous.start(), previous.end()));
			}
			if (previous == null || period.end().isAfter(previous.end())) previous = period;
		}
		return found;
	}
}
