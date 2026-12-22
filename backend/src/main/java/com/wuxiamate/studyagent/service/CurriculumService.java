package com.wuxiamate.studyagent.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.wuxiamate.exam.dao.ExamDao;
import com.wuxiamate.exam.dto.Exam;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.global.validation.InputLimits;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Edition;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.KnowledgeStage;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Link;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Qualification;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Stage;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Subject;
import com.wuxiamate.studyagent.client.AgentDraft;
import com.wuxiamate.studyagent.client.StudyAgentClient;
import com.wuxiamate.studyagent.client.StudyAgentClient.GuideDraft;
import com.wuxiamate.studyagent.dto.CurriculumRequest;
import com.wuxiamate.studyagent.dto.CurriculumResponse;
import com.wuxiamate.studyagent.dto.CurriculumResponse.Diagnosis;
import com.wuxiamate.studyagent.dto.CurriculumResponse.ExamRef;
import com.wuxiamate.studyagent.dto.CurriculumResponse.Item;
import com.wuxiamate.studyagent.dto.CurriculumResponse.Material;
import com.wuxiamate.studyagent.dto.StudyTargetResponse;
import com.wuxiamate.studyagent.service.CurriculumSlots.Slot;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.Occupation;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** 학습 에이전트의 시험 검색과 1주일 커리큘럼 생성 (에이전트 초안 검증, 실패 시 규칙 기반 대체) */
@Slf4j
@Service
@RequiredArgsConstructor
public class CurriculumService {

	private static final int START_DATE_MAX_DAYS = 30;
	private static final int DETAIL_MAX = 300;
	private static final int WEEK_GOAL_MAX = 100;
	private static final int NOTE_MAX = 60;
	private static final int KEYWORD_MAX = 40;
	private static final int KEYWORD_COUNT = 3;
	private static final Map<String, String> FIELD_LABELS = Map.of("cert", "자격증", "language", "어학", "growth",
			"자기계발", "ncs", "NCS");
	private static final Map<String, String> GENERAL_PROFILES = Map.of("cert", "cert-general", "language",
			"lang-general", "growth", "growth-general", "ncs", "ncs-general");
	private static final Map<String, List<Link>> FIELD_LINKS = Map.of(
			"cert", List.of(new Link("큐넷 시험 일정과 출제기준", "https://www.q-net.or.kr")),
			"ncs", List.of(new Link("NCS 국가직무능력표준", "https://www.ncs.go.kr")));
	private static final List<String> STAGE_WORDS = List.of("필기", "실기", "1차", "2차");
	private static final Pattern URL = Pattern.compile("(?i)https?://|www\\.|\\]\\(");
	private static final Pattern URL_SCHEME = Pattern.compile("^https?://");
	private static final Pattern CLOCK = Pattern.compile("\\d{1,2}\\s*:\\s*\\d{2}");
	private static final String RULE_NOTICE = "에이전트가 지금 답하지 못해 기본 커리큘럼으로 짰어요.";
	private static final String GUIDE_NOTICE = "안내 문구는 기본 문구로 채웠어요. 강의와 시간 배분은 그대로 쓸 수 있어요.";

	private final StudyAgentCatalog studyAgentCatalog;
	private final StudyAgentLimiter studyAgentLimiter;
	private final StudyAgentClient studyAgentClient;
	private final ExamDao examDao;
	private final AppTime appTime;
	private final UserDao userDao;
	private final StudyProgress studyProgress;
	private final LectureService lectureService;
	private final StudyMethodService studyMethodService;

	// ------------------------------------------------------------
	// 1. 시험 종목 검색
	// ------------------------------------------------------------

	/** 1. 종목 목록에서 이름·별칭으로 최대 20개 검색, 지식 있는 종목은 에이전트 맞춤 표시 */
	public List<StudyTargetResponse> search(String query) {
		return studyAgentCatalog.search(query).stream()
				.map(item -> StudyTargetResponse.of(item, studyAgentCatalog.agentReady(item.code())))
				.toList();
	}

	// ------------------------------------------------------------
	// 2. 커리큘럼 생성
	// ------------------------------------------------------------

	/**
	 * 1주일 커리큘럼 생성
	 * 1. 입력 검증과 재료 고르기 (오류 400 VALIDATION_FAILED, 남은 시간이 없으면 400 STUDY_SLOTS_PASSED)
	 * 2. 하루 요청 한도 차감 (초과 429 STUDY_AGENT_LIMIT)
	 * 3. 정보처리기사는 서버가 확정한 계획에 출력 전용 프롬프트의 안내 문구만 붙임
	 * 4. 그 밖의 시험은 에이전트 초안을 검증해 사용
	 * 5. 서버 꺼짐·시간 초과·검증 실패면 기본 문구 또는 대체 주제로 source=RULE 응답
	 */
	public CurriculumResponse generate(UUID userId, CurriculumRequest request) {
		CurriculumContext context = prepare(userId, request);
		int remaining = studyAgentLimiter.consume(userId);
		if (context.roadmap() != null) {
			return guided(context, remaining);
		}
		Optional<AgentDraft> draft = studyAgentClient.plan(payload(context)).filter(found -> accept(context, found));
		if (draft.isPresent()) {
			return fromDraft(context, draft.get(), remaining);
		}
		return new CurriculumResponse("RULE", context.grounded(), context.basis(), context.phase(), context.daysLeft(),
				context.exam(), null, null, RuleBasedCurriculum.build(context), materials(context, List.of()),
				RULE_NOTICE, remaining, null, null);
	}

	/**
	 * 입력 검증과 재료 고르기
	 * 1. 시작일은 오늘~30일 뒤
	 * 2. 종목 코드는 자격증 분야에서 목록에 있는 코드만, 이름은 목록 이름으로 확정
	 * 3. 단계가 둘 이상인 종목은 단계 필수, 하나면 자동 선택
	 * 4. 내 시험으로 남은 기간 단계 결정
	 * 5. 시험일(없으면 최신)에 맞는 출제기준 판에 그 단계가 있으면 grounded, 학습 방식은 지식 단계의 것,
	 *    없으면 분야 일반 학습 방식
	 * 6. 칸 → 구간, 공식 링크 결정
	 */
	private CurriculumContext prepare(UUID userId, CurriculumRequest request) {
		LocalDate today = appTime.today();
		if (request.startDate().isBefore(today) || request.startDate().isAfter(today.plusDays(START_DATE_MAX_DAYS))) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		Qualification qualification = null;
		if (request.targetCode() != null) {
			if (!"cert".equals(request.field())) {
				throw new BusinessException(ErrorCode.VALIDATION_FAILED);
			}
			qualification = studyAgentCatalog.qualification(request.targetCode())
					.orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED));
		}
		String targetName = qualification == null ? request.targetName().strip() : qualification.name();
		Stage stage = stage(qualification, request.stage());
		String stageLabel = stage == null ? "" : stage.label();
		boolean information = "1320".equals(request.targetCode());
		if (!information && (request.studyMode() != null || request.examId() != null)) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		ExamRef exam = null;
		if (request.examId() == null) {
			if (request.studyMode() == null) exam = matchExam(userId, targetName, stageLabel, request.startDate());
		} else {
			exam = examDao.findAllVisible(userId).stream()
						.filter(e -> e.getId().equals(request.examId()) && e.getName().equals(targetName + " " + stageLabel)
								&& e.getExamDate().isAfter(request.startDate()))
						.map(e -> new ExamRef(e.getId(), e.getName(), e.getExamDate())).findFirst()
						.orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED));
		}
		var slots = CurriculumSlots.build(request.startDate(), request.slots(),
				today.atTime(appTime.timeOfDay()));
		if (information && exam != null && request.studyMode() != null) {
			var deadline = exam.date();
			slots = slots.stream().filter(slot -> slot.date().isBefore(deadline)).toList();
		}
		if (slots.isEmpty()) throw new BusinessException(ErrorCode.STUDY_SLOTS_PASSED);
		Integer daysLeft = exam == null ? null : (int) ChronoUnit.DAYS.between(request.startDate(), exam.date());
		Edition edition = qualification == null || stage == null ? null
				: studyAgentCatalog.edition(qualification.code(), exam == null ? null : exam.date()).orElse(null);
		KnowledgeStage knowledgeStage = edition == null || edition.stages().size() < stage.seq() ? null
				: edition.stages().get(stage.seq() - 1);
		boolean grounded = knowledgeStage != null;
		var profile = studyAgentCatalog.profile(grounded ? knowledgeStage.profile()
				: GENERAL_PROFILES.get(request.field()));
		List<Link> links = grounded || information
				? studyAgentCatalog.knowledge(qualification.code()).orElseThrow().officialLinks()
				: FIELD_LINKS.getOrDefault(request.field(), List.of());
		String preference = Objects.toString(request.request(), "").strip();
		Occupation occupation = userDao.findById(userId).map(User::getOccupation).orElse(null);
		StudyRoadmap roadmap = null;
		List<Item> items = null;
		StudyMethod method = null;
		if (request.studyMode() != null && grounded) {
			var history = studyProgress.history(userId, stage.seq());
			slots = CurriculumSlots.learningBlocks(slots, request.studyMode(), history.entries());
			method = studyMethodService.find(stage.seq(), request.studyMode()).orElse(null);
			roadmap = StudyRoadmap.build(knowledgeStage.subjects(), request.studyMode(), preference, method,
					history.entries(), slots, request.startDate(), daysLeft);
			slots = roadmap.work().stream().map(StudyRoadmap.Work::slot).toList();
			items = new CurriculumPlanner(knowledgeStage.subjects(), request.studyMode(), stage.seq() == 1,
					lectureService.shelves(userId, knowledgeStage.subjects(), history.entries()))
					.plan(roadmap.work().stream().map(CurriculumService::task).toList());
		}
		return new CurriculumContext(request.field(), FIELD_LABELS.get(request.field()), targetName, stageLabel, request.studyMode(),
				grounded, grounded ? edition.label() : null, knowledgeStage,
				grounded || stage == null ? List.of() : stage.subjects(), profile,
				phase(daysLeft), daysLeft, exam, occupation == null ? null : occupation.getLabel(), preference, slots, links,
				roadmap, items, method, method == null ? List.of() : method.rules(occupation));
	}

	private static CurriculumPlanner.Task task(StudyRoadmap.Work work) {
		var slot = work.slot();
		return new CurriculumPlanner.Task(slot.slotId(), slot.date(), LocalTime.of(slot.startHour(), 0), slot.minutes(),
				work.unit(), work.activity(), work.reason(), work.resumeMinutes(), work.previousTitle(), true);
	}

	/** 1. 단계 없는 종목·직접 입력은 null, 단계 하나는 자동, 둘 이상은 요청 단계 필수 (없으면 400) */
	private Stage stage(Qualification qualification, Integer requested) {
		if (qualification == null || qualification.stages().isEmpty()) {
			return null;
		}
		if (qualification.stages().size() == 1) {
			return qualification.stages().getFirst();
		}
		return qualification.stages().stream()
				.filter(stage -> requested != null && stage.seq() == requested)
				.findFirst()
				.orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED));
	}

	/**
	 * 남은 기간 계산에 쓸 내 시험 찾기
	 * 1. 시작일 이후 시험 중 이름에 시험 이름이 들어간 것
	 * 2. 단계가 있으면 그 단계 이름이 든 시험 우선, 없으면 다른 단계 이름이 없는 시험
	 * 3. 가장 가까운 시험, 없으면 null
	 */
	private ExamRef matchExam(UUID userId, String targetName, String stageLabel, LocalDate startDate) {
		String target = StudyAgentCatalog.normalize(targetName);
		List<Exam> candidates = examDao.findAllVisible(userId).stream()
				.filter(exam -> !exam.getExamDate().isBefore(startDate))
				.filter(exam -> StudyAgentCatalog.normalize(exam.getName()).contains(target))
				.toList();
		if (!stageLabel.isEmpty()) {
			var sameStage = candidates.stream()
					.filter(exam -> exam.getName().contains(stageLabel)).toList();
			candidates = !sameStage.isEmpty() ? sameStage : candidates.stream()
					.filter(exam -> STAGE_WORDS.stream().noneMatch(word -> exam.getName().contains(word)))
					.toList();
		}
		return candidates.stream()
				.min(Comparator.comparing(Exam::getExamDate))
				.map(exam -> new ExamRef(exam.getId(), exam.getName(), exam.getExamDate()))
				.orElse(null);
	}

	/** 1. 29일 이상·시험 없음 base, 8~28일 focus, 7일 이내 final */
	private static String phase(Integer daysLeft) {
		if (daysLeft == null || daysLeft >= 29) {
			return "base";
		}
		return daysLeft >= 8 ? "focus" : "final";
	}

	// ------------------------------------------------------------
	// 3. 에이전트 요청 재료
	// ------------------------------------------------------------

	/**
	 * 에이전트 서버에 보낼 재료
	 * 1. 분야·시험·학습 방식·단계·직업·요청문·구간만 담음 (닉네임·사용자 ID·시험 ID 제외)
	 * 2. 근거 있는 시험은 과목 code·주요 항목, 그 밖은 참고 과목명만
	 */
	private Map<String, Object> payload(CurriculumContext context) {
		var target = new LinkedHashMap<String, Object>();
		target.put("name", context.targetName());
		target.put("stage", context.stageLabel());
		target.put("grounded", context.grounded());
		if (context.grounded()) {
			target.put("format", context.knowledgeStage().format());
			target.put("passRule", context.knowledgeStage().passRule());
			target.put("subjects", context.subjects());
		} else {
			target.put("referenceSubjects", context.referenceSubjects());
		}
		var profile = new LinkedHashMap<String, Object>();
		profile.put("code", context.profile().code());
		profile.put("tags", context.profile().tags());
		profile.put("requiredTags", context.profile().requiredTags());
		profile.put("rules", context.profile().rules());
		profile.put("phaseRule", context.profile().phaseRules().getOrDefault(context.phase(), ""));
		var phase = new HashMap<String, Object>();
		phase.put("code", context.phase());
		phase.put("daysLeft", context.daysLeft());
		var slots = context.slots().stream().map(slot -> Map.<String, Object>of(
				"slotId", slot.slotId(), "date", slot.date().toString(), "weekday", slot.weekdayLabel(),
				"start", slot.time(), "end", slot.end(), "minutes", slot.minutes())).toList();
		var payload = new LinkedHashMap<String, Object>();
		payload.put("field", Map.of("code", context.field(), "label", context.fieldLabel()));
		payload.put("target", target);
		payload.put("profile", profile);
		payload.put("phase", phase);
		if (context.job() != null) payload.put("job", context.job());
		payload.put("learnerRequest", context.request());
		payload.put("slots", slots);
		payload.put("titleMax", InputLimits.PLAN_TITLE_MAX);
		return payload;
	}

	// ------------------------------------------------------------
	// 4. 확정된 계획의 안내 문구
	// ------------------------------------------------------------

	/**
	 * 서버가 확정한 계획에 안내 문구를 붙여 응답 조립
	 * 1. 항목 수·ID가 다르거나 답이 없으면 모두 기본 문구 (source=RULE)
	 * 2. 규칙을 어긴 항목만 기본 문구로 대체하고 나머지는 사용
	 */
	private CurriculumResponse guided(CurriculumContext context, int remaining) {
		var items = context.items();
		var ids = items.stream().map(Item::slotId).collect(Collectors.toSet());
		var draft = studyAgentClient.guides(guidePayload(context))
				.filter(found -> found.items() != null && found.items().size() == ids.size()
						&& found.items().stream().map(GuideDraft.Item::slotId).collect(Collectors.toSet()).equals(ids))
				.orElse(null);
		String goal = null;
		if (draft != null) {
			var texts = draft.items().stream().collect(Collectors.toMap(GuideDraft.Item::slotId, item -> item));
			items = items.stream().map(item -> {
				var text = texts.get(item.slotId());
				String reason = StudyGuide.rejection(text, item.blocks());
				if (reason == null) return item.withGuide(new StudyGuide(text.focus(), text.todo(), text.check()));
				log.info("안내 문구를 기본 문구로 대체 ({}, {})", item.activity(), reason);
				return item;
			}).toList();
			goal = StudyGuide.goal(draft.weekGoal());
		}
		return new CurriculumResponse(draft == null ? "RULE" : "LLM", context.grounded(), context.basis(), context.phase(),
				context.daysLeft(), context.exam(), goal == null ? "개념".equals(context.studyMode())
						? "배운 개념을 자료 없이 설명할 수 있어요" : "반복해서 틀리는 유형을 말할 수 있어요" : goal,
				null, items, materials(context, List.of()), draft == null ? GUIDE_NOTICE : null, remaining,
				context.roadmap(), context.subjects());
	}

	/**
	 * 출력 전용 프롬프트에 보낼 재료
	 * 1. 확정된 과목·항목·시간 배분의 종류만 담고 날짜·시각·링크·사용자 ID는 제외
	 * 2. 이전에 사용자가 고친 제목은 보내지 않음
	 */
	private Map<String, Object> guidePayload(CurriculumContext context) {
		var learner = new LinkedHashMap<String, Object>();
		learner.put("job", context.job());
		learner.put("stage", context.stageLabel());
		learner.put("mode", context.studyMode());
		learner.put("phase", context.phase());
		learner.put("note", context.request());
		var planner = new CurriculumPlanner(context.subjects(), context.studyMode(), true, Map.of());
		var units = context.roadmap().work().stream()
				.collect(Collectors.toMap(work -> work.slot().slotId(), StudyRoadmap.Work::unit));
		var learned = new LinkedHashSet<String>();
		var items = new ArrayList<Map<String, Object>>();
		for (Item item : context.items()) {
			var unit = units.get(item.slotId());
			boolean week = "review".equals(unit.key()) || "general".equals(unit.key());
			var fixed = new LinkedHashMap<String, Object>();
			fixed.put("slotId", item.slotId());
			fixed.put("activity", item.activity());
			fixed.put("subject", context.subjects().stream().filter(s -> s.code().equals(unit.subject()))
					.map(Subject::name).findFirst().orElse(week ? "이번 주에 공부한 내용" : "전 범위"));
			fixed.put("topic", CurriculumPlanner.topic(unit));
			fixed.put("concepts", week ? List.copyOf(learned) : planner.concepts(unit));
			var part = item.lecture();
			fixed.put("lecture", part == null ? null : Map.of("title", part.title(), "part",
					part.startSeconds() == 0 ? "first" : part.endSeconds() == part.durationSeconds() ? "last" : "continue"));
			fixed.put("blocks", item.blocks().stream().map(StudyBlocks.Block::kind).toList());
			items.add(fixed);
			if (!week) learned.add(CurriculumPlanner.topic(unit));
		}
		var payload = new LinkedHashMap<String, Object>();
		payload.put("learner", learner);
		payload.put("method", context.guideRules());
		payload.put("items", items);
		return payload;
	}

	// ------------------------------------------------------------
	// 5. 에이전트 초안 검증과 조립
	// ------------------------------------------------------------

	/**
	 * 에이전트 초안 재검증 (외부 입력으로 취급)
	 * 1. 구간마다 항목 정확히 1개, 구간 ID가 입력과 같음
	 * 2. 태그는 학습 방식 태그 안, 과목은 시험 지식 code·none·비어 있음만
	 * 3. 제목 1~100자, 설명 300자 이하, 목표 100자 이하, URL·마크다운 링크 없음, 제목에 시각 없음
	 * 4. 하나라도 틀리면 거부 사유를 기록하고 false
	 */
	private boolean accept(CurriculumContext context, AgentDraft draft) {
		String reason = rejection(context, draft);
		if (reason != null) {
			log.warn("학습 에이전트 초안 거부: {}", reason);
		}
		return reason == null;
	}

	/** 1. 거부 사유 문자열, 통과면 null */
	private String rejection(CurriculumContext context, AgentDraft draft) {
		if (draft.items() == null || draft.items().size() != context.slots().size()) {
			return "항목 수";
		}
		var expected = context.slots().stream().map(Slot::slotId).collect(Collectors.toSet());
		var seen = new HashSet<String>();
		var subjectCodes = context.subjects().stream().map(Subject::code).collect(Collectors.toSet());
		for (var item : draft.items()) {
			if (item == null || !expected.contains(item.slotId()) || !seen.add(item.slotId())) {
				return "구간 ID";
			}
			if (!context.profile().tags().contains(item.tag())) {
				return "태그";
			}
			if (item.subject() != null && !item.subject().isEmpty() && !"none".equals(item.subject())
					&& !subjectCodes.contains(item.subject())) {
				return "과목";
			}
			if (!validText(item.title(), 1, InputLimits.PLAN_TITLE_MAX) || CLOCK.matcher(item.title()).find()) {
				return "제목";
			}
			if (item.detail() != null && !validText(item.detail(), 0, DETAIL_MAX)) {
				return "설명";
			}
		}
		if (draft.weekGoal() != null && !validText(draft.weekGoal(), 0, WEEK_GOAL_MAX)) {
			return "주간 목표";
		}
		return null;
	}

	/** 1. 길이(코드 포인트) 범위 안이고 URL·마크다운 링크가 없는지 */
	private static boolean validText(String value, int min, int max) {
		if (value == null) {
			return false;
		}
		int length = value.strip().codePointCount(0, value.strip().length());
		return length >= min && length <= max && !URL.matcher(value).find();
	}

	/**
	 * 초안으로 응답 조립
	 * 1. 구간 순서대로 구간 시각과 초안의 태그·제목·설명을 합침
	 * 2. 진단의 약한 과목 code는 시험 지식 과목 이름으로 바꾸고 모르는 code는 버림
	 * 3. 학습자료는 공식 링크와 검색어로 만든 유튜브 검색 주소
	 */
	private CurriculumResponse fromDraft(CurriculumContext context, AgentDraft draft, int remaining) {
		var byId = new HashMap<String, AgentDraft.Item>();
		draft.items().forEach(item -> byId.put(item.slotId(), item));
		var items = new ArrayList<Item>();
		for (Slot slot : context.slots()) {
			var item = byId.get(slot.slotId());
			String detail = item.detail() == null || item.detail().isBlank() ? null : item.detail().strip();
			items.add(Item.simple(slot, item.tag(), item.title().strip(), detail));
		}
		return new CurriculumResponse("LLM", context.grounded(), context.basis(), context.phase(), context.daysLeft(), context.exam(),
				blankToNull(draft.weekGoal()), diagnosis(context, draft.diagnosis()), items,
				materials(context, Objects.requireNonNullElse(draft.searchKeywords(), List.of())), null, remaining, null, null);
	}

	/** 1. 진단이 비었으면 null, 응시 횟수 0~20, 메모는 60자·URL 없음일 때만 */
	private Diagnosis diagnosis(CurriculumContext context, AgentDraft.Diagnosis found) {
		if (found == null) {
			return null;
		}
		var names = new HashMap<String, String>();
		context.subjects().forEach(subject -> names.put(subject.code(), subject.name()));
		var weak = Objects.requireNonNullElse(found.weakSubjects(), List.<String>of()).stream()
				.map(names::get).filter(Objects::nonNull).distinct().toList();
		int attempts = found.attempts() == null ? 0 : Math.clamp(found.attempts(), 0, 20);
		String note = found.note() != null && validText(found.note(), 1, NOTE_MAX) ? found.note().strip() : null;
		if (attempts == 0 && weak.isEmpty() && note == null) {
			return null;
		}
		return new Diagnosis(attempts, weak, note);
	}

	/**
	 * 학습자료 목록
	 * 1. 공식 링크 (시험 지식 또는 분야 기본)
	 * 2. 정보처리기사는 공부법을 정할 때 참고한 글의 출처만 더함 (강의는 계획마다 붙어 있음)
	 * 3. 검색어(최대 3개, 40자, URL 없음)로 유튜브 검색 주소, 없으면 시험 이름 강의·기출 해설
	 * 4. 수련록 회고 안내
	 */
	private List<Material> materials(CurriculumContext context, List<String> keywords) {
		var result = new ArrayList<Material>();
		context.officialLinks().forEach(link -> result.add(new Material("공식", link.title(), link.url())));
		if (context.roadmap() != null) {
			if (context.method() != null) {
				context.method().sources().stream().filter(source -> URL_SCHEME.matcher(source.url()).find())
						.forEach(source -> result.add(new Material("참고", source.title(), source.url())));
			}
			return result;
		}
		var queries = keywords.stream()
				.filter(keyword -> keyword != null && validText(keyword, 2, KEYWORD_MAX))
				.map(String::strip).distinct().limit(KEYWORD_COUNT).toList();
		if (queries.isEmpty()) {
			queries = List.of(context.display() + " 강의", context.display() + " 기출 해설");
		}
		queries.forEach(query -> result.add(new Material("유튜브", query,
				"https://www.youtube.com/results?search_query=" + URLEncoder.encode(query, StandardCharsets.UTF_8))));
		result.add(new Material("수련", "하루 끝에 수련록 한 줄 회고", null));
		return result;
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}
}
