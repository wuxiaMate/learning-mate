package com.wuxiamate.studyagent.service;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.util.function.ToIntFunction;

import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import com.wuxiamate.studyagent.catalog.StudyAgentCatalog;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 단원별 문제은행(classpath의 JSON)에서 기출 유형 문제를 뽑는다. */
@Service
public class StudyQuestionService {

	/** 난이도와 화면에 쓰는 이름 */
	public enum Level {
		easy("하"), normal("중"), hard("상");

		final String label;

		Level(String label) {
			this.label = label;
		}
	}

	public static final int SHEET_SIZE = 20;
	public static final int EXTRA_SIZE = 10;
	// 단원 문제지 20문제의 난이도 구성. 실제 기출은 하와 중이 비슷하고 상은 드물다
	private static final Map<Level, Integer> SHEET = Map.of(Level.easy, 9, Level.normal, 9, Level.hard, 2);

	/** 문제은행 파일 하나 (과목 하나) */
	record BankFile(String targetCode, int stage, LocalDate editionFrom, List<JsonNode> items) {
	}

	/** 문제 하나. source는 바탕이 된 유형이고 body는 문제지에 그대로 싣는 내용 */
	private record Question(String id, Level level, String source, JsonNode body) {
	}

	private final Map<String, List<Question>> bank = new HashMap<>();

	/** 1. 최신 출제기준 판의 문제만 단원별로 모음, 문제지를 만들 수 없는 단원이 있으면 서버를 켜지 않음 */
	public StudyQuestionService(JsonMapper jsonMapper, ResourcePatternResolver resolver,
			StudyAgentCatalog studyAgentCatalog) throws IOException {
		var edition = studyAgentCatalog.edition(StudyMethodService.TARGET_CODE, null).orElseThrow().effectiveFrom();
		for (var resource : resolver.getResources("classpath*:studyagent/questions/*.json")) {
			var file = jsonMapper.readValue(resource.getContentAsByteArray(), BankFile.class);
			if (!file.targetCode().equals(StudyMethodService.TARGET_CODE) || !file.editionFrom().equals(edition)) continue;
			for (JsonNode item : file.items()) {
				bank.computeIfAbsent(key(file.stage(), item.path("unitKey").asString()), key -> new ArrayList<>())
						.add(new Question(item.path("id").asString(), Level.valueOf(item.path("level").asString()),
								item.path("source").asString(), item));
			}
		}
		bank.forEach((key, questions) -> SHEET.forEach((level, size) -> Assert.isTrue(
				questions.stream().filter(question -> question.level() == level).count() >= Math.max(size, EXTRA_SIZE),
				"문제가 모자란 단원: " + key + " " + level)));
	}

	/** 1. 단원의 문제은행이 있는지 확인 */
	public boolean exists(int stage, String unitKey) {
		return bank.containsKey(key(stage, unitKey));
	}

	/** 1. 사용자마다 다른 20문제를 쉬운 순서로 반환, 다시 받아도 같은 문제 */
	public List<JsonNode> sheet(UUID userId, int stage, String unitKey) {
		var random = new Random(Objects.hash(userId, stage, unitKey));
		var picked = new ArrayList<JsonNode>();
		for (Level level : Level.values()) {
			picked.addAll(pick(stage, unitKey, level, SHEET.get(level), List.of(), random));
		}
		return picked;
	}

	/** 1. 고른 난이도에서 10문제 반환, 이미 받은 문제(used, 받은 횟수만큼 들어 있음)는 새 문제가 모자랄 때만 다시 사용 */
	public List<JsonNode> extra(int stage, String unitKey, Level level, Collection<String> used) {
		return pick(stage, unitKey, level, EXTRA_SIZE, used, new Random());
	}

	/** 1. 섞은 뒤 덜 받은 문제, 아직 고르지 않은 유형 순서로 고름 */
	private List<JsonNode> pick(int stage, String unitKey, Level level, int size, Collection<String> used, Random random) {
		var questions = new ArrayList<>(bank.getOrDefault(key(stage, unitKey), List.of()).stream()
				.filter(question -> question.level() == level).toList());
		Collections.shuffle(questions, random);
		ToIntFunction<Question> received = question -> Collections.frequency(used, question.id());
		questions.sort(Comparator.comparingInt(received));

		var sources = new HashMap<String, Integer>();
		var turns = new HashMap<String, Integer>();
		questions.forEach(question -> turns.put(question.id(), sources.merge(question.source(), 1, Integer::sum)));
		return questions.stream().sorted(Comparator.comparingInt(received).thenComparing(question -> turns.get(question.id())))
				.limit(size).map(Question::body).toList();
	}

	private static String key(int stage, String unitKey) {
		return stage + ":" + unitKey;
	}
}
