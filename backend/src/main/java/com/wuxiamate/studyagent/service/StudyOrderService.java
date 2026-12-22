package com.wuxiamate.studyagent.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.wuxiamate.global.validation.TextLength;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog;
import com.wuxiamate.studyagent.client.StudyAgentClient;
import com.wuxiamate.studyagent.client.StudyAgentClient.OrderDraft;
import com.wuxiamate.studyagent.dto.CurriculumRequest;
import com.wuxiamate.studyagent.service.StudyMaterialService.UnitSummary;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;

/** 정보처리기사 단원을 공부할 순서 정하기 (학습자의 바람은 에이전트가 읽고, 실패하면 기본 순서) */
@Service
@RequiredArgsConstructor
public class StudyOrderService {

	private static final int REASON_MAX = 100;
	private static final String BASE_REASON = "기본 순서로 정했어요. 자료가 준비된 단원이 먼저, 나머지는 과목을 번갈아 와요.";
	private static final String FAILED_REASON = "에이전트가 지금 답하지 못해 기본 순서로 정했어요.";

	private final StudyAgentCatalog studyAgentCatalog;
	private final StudyMaterialService studyMaterialService;
	private final StudyMethodService studyMethodService;
	private final StudyAgentLimiter studyAgentLimiter;
	private final StudyAgentClient studyAgentClient;

	public record Request(@NotNull @Min(1) @Max(2) Integer stage,
			@TextLength(max = CurriculumRequest.REQUEST_MAX) String request) {
	}

	/** source: LLM(바람 반영), BASE(바람 없음), RULE(에이전트 실패로 기본 순서) */
	public record Order(String source, String reason, List<String> unitKeys) {
	}

	/**
	 * 단원 순서 정하기
	 * 1. 바람을 적지 않았으면 기본 순서 (AI와 하루 요청 한도를 쓰지 않음)
	 * 2. 적었으면 한도 차감 후 에이전트에 단원 목록과 바람만 전달
	 * 3. 단원이 빠지거나 겹치면 결과를 버리고 기본 순서로 대체
	 */
	public Order order(UUID userId, Request request) {
		var units = baseOrder(request.stage());
		var keys = units.stream().map(StudyRoadmap.Unit::key).toList();
		String wish = Objects.toString(request.request(), "").strip();
		if (wish.isEmpty()) return new Order("BASE", BASE_REASON, keys);
		studyAgentLimiter.consume(userId);
		return studyAgentClient.order(Map.of("request", wish, "units", units.stream().map(StudyOrderService::material).toList()))
				.filter(draft -> complete(draft, keys))
				.map(draft -> new Order("LLM", reason(draft), List.copyOf(draft.keys())))
				.orElseGet(() -> new Order("RULE", FAILED_REASON, keys));
	}

	/** 1. 학습 자료가 있는 단원 → 조사한 공부법의 과목 비중과 순서 (공부법이 없으면 과목마다 한 단원씩) */
	private List<StudyRoadmap.Unit> baseOrder(int stage) {
		var ready = studyMaterialService.overview(stage).stream().flatMap(subject -> subject.units().stream())
				.filter(unit -> unit.steps() > 0).map(UnitSummary::unitKey).collect(Collectors.toSet());
		var method = studyMethodService.find(stage, "개념").orElse(null);
		List<String> subjects = method == null ? List.of() : method.content().subjectOrder();
		var units = new ArrayList<>(StudyRoadmap.units(studyAgentCatalog.edition(StudyMethodService.TARGET_CODE, null)
				.orElseThrow().stages().get(stage - 1).subjects(), "개념").values());
		units.sort(Comparator.<StudyRoadmap.Unit, Boolean>comparing(unit -> !ready.contains(unit.key()))
				.thenComparingDouble(unit -> StudyRoadmap.turn(unit, method))
				.thenComparingInt(unit -> subjects.indexOf(unit.subject())));
		return units;
	}

	/** 1. scope("과목 · 단원")를 과목과 단원 이름으로 나눔 */
	private static Map<String, String> material(StudyRoadmap.Unit unit) {
		String[] names = unit.scope().split(" · ", 2);
		return Map.of("key", unit.key(), "subject", names[0], "name", names[1]);
	}

	private static boolean complete(OrderDraft draft, List<String> keys) {
		return draft.keys() != null && draft.keys().size() == keys.size()
				&& new HashSet<>(draft.keys()).equals(new HashSet<>(keys));
	}

	private static String reason(OrderDraft draft) {
		return Optional.ofNullable(draft.reason()).filter(text -> CurriculumService.validText(text, 1, REASON_MAX))
				.map(String::strip).orElse("적어 주신 바람을 순서에 반영했어요.");
	}
}
