package com.wuxiamate.studyagent.catalog;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.databind.json.JsonMapper;

/** 학습 에이전트의 시험 종목 목록, 시험 지식, 학습 방식을 클래스패스 JSON에서 읽어 둔다. */
@Component
public class StudyAgentCatalog {

	private static final int SEARCH_LIMIT = 20;

	/** 공공데이터 종목 한 건 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Qualification(String code, String name, List<String> aliases, String grade, String kind,
			String field, String subfield, List<Stage> stages) {
	}

	/** 종목의 시험 단계(필기·실기 등)와 공공데이터 과목명 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Stage(int seq, String label, String format, int minutes, List<String> subjects) {
	}

	/** 종목 목록 파일 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	private record QualificationFile(List<Qualification> items) {
	}

	/** 사람이 정리한 시험 지식 (출제기준 적용 기간별 판) */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Knowledge(String key, String code, String name, List<Edition> editions,
			List<Link> officialLinks, String sourceCheckedAt) {
	}

	/** 출제기준 한 판: 이름, 적용 기간, 단계 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Edition(String label, LocalDate effectiveFrom, LocalDate effectiveTo,
			List<KnowledgeStage> stages) {

		/** 1. 날짜가 적용 기간 안인지 */
		public boolean covers(LocalDate date) {
			return !date.isBefore(effectiveFrom) && !date.isAfter(effectiveTo);
		}
	}

	/** 시험 지식의 단계별 학습 방식·형식·합격 기준·과목 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record KnowledgeStage(String code, String label, String profile, String format, String passRule,
			List<Subject> subjects) {
	}

	/**
	 * 과목(또는 실기 영역) code와 주요 항목
	 * - shortName: 일정표에 쓰는 짧은 이름
	 * - lectureName: 강의 검색에 쓸 이름 (과목 이름과 다를 때만, 없으면 null)
	 * - concepts: 항목마다 대표 개념 (안내 문구 작성용)
	 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Subject(String code, String name, String shortName, String lectureName, List<String> topics,
			Map<String, List<String>> concepts) {

		/** 1. 강의 검색과 제목 확인에 쓰는 이름 */
		public String searchName() {
			return lectureName == null ? name : lectureName;
		}
	}

	/** 공식 안내 링크 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Link(String title, String url) {
	}

	/** 학습 방식: 태그, 필수 태그, 규칙, 남은 기간 단계별 규칙, 규칙 기반 대체 주제 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Profile(String code, String label, List<String> tags, List<String> requiredTags,
			List<String> rules, Map<String, String> phaseRules, List<List<String>> fallback) {
	}

	private final List<Qualification> qualifications;
	private final Map<String, Qualification> qualificationsByCode = new HashMap<>();
	private final Map<String, Knowledge> knowledgeByCode = new HashMap<>();
	private final Map<String, Profile> profiles = new HashMap<>();

	// ------------------------------------------------------------
	// 1. 초기화와 검증
	// ------------------------------------------------------------

	/**
	 * 1. 종목 목록·시험 지식·학습 방식 JSON을 읽음
	 * 2. 코드 중복, 지식이 가리키는 학습 방식 누락, 출제기준 판 없음·기간 겹침, 대체 주제 태그·항목별 개념 오류면
	 *    IllegalArgumentException으로 초기화 중단
	 */
	@Autowired
	public StudyAgentCatalog(ResourcePatternResolver resolver, JsonMapper mapper) throws IOException {
		var file = mapper.readValue(
				resolver.getResource("classpath:studyagent/qualifications.json").getContentAsByteArray(),
				QualificationFile.class);
		qualifications = List.copyOf(file.items());
		for (var item : qualifications) {
			Assert.isNull(qualificationsByCode.put(item.code(), item), "종목 코드 중복: " + item.code());
		}
		for (var resource : resolver.getResources("classpath*:studyagent/profiles/*.json")) {
			var profile = mapper.readValue(resource.getContentAsByteArray(), Profile.class);
			Assert.isTrue(profile.tags().containsAll(profile.requiredTags()), "필수 태그 오류: " + profile.code());
			Assert.isTrue(profile.fallback().stream().allMatch(topic -> topic.size() == 2
					&& profile.tags().contains(topic.getFirst())), "대체 주제 오류: " + profile.code());
			profiles.put(profile.code(), profile);
		}
		for (var resource : resolver.getResources("classpath*:studyagent/knowledge/*.json")) {
			var knowledge = mapper.readValue(resource.getContentAsByteArray(), Knowledge.class);
			Assert.isTrue(qualificationsByCode.containsKey(knowledge.code()), "목록에 없는 지식: " + knowledge.code());
			Assert.notEmpty(knowledge.editions(), "출제기준 판 없음: " + knowledge.code());
			var editions = knowledge.editions().stream().sorted(Comparator.comparing(Edition::effectiveFrom)).toList();
			for (int index = 0; index < editions.size(); index++) {
				var edition = editions.get(index);
				Assert.isTrue(!edition.effectiveTo().isBefore(edition.effectiveFrom()), "적용 기간 오류: " + edition.label());
				Assert.isTrue(index == 0 || editions.get(index - 1).effectiveTo().isBefore(edition.effectiveFrom()),
						"적용 기간 겹침: " + edition.label());
				for (var stage : edition.stages()) {
					Assert.isTrue(profiles.containsKey(stage.profile()), "학습 방식 누락: " + stage.profile());
					stage.subjects().forEach(subject -> Assert.isTrue(subject.shortName() != null
							&& subject.concepts() != null && subject.concepts().keySet().containsAll(subject.topics()),
							"과목 짧은 이름 또는 항목별 개념 누락: " + subject.code()));
				}
			}
			knowledgeByCode.put(knowledge.code(), knowledge);
		}
		for (var field : List.of("cert", "lang", "growth", "ncs")) {
			Assert.isTrue(profiles.containsKey(field + "-general"), "일반 학습 방식 누락: " + field);
		}
	}

	// ------------------------------------------------------------
	// 2. 종목 검색
	// ------------------------------------------------------------

	/**
	 * 종목 검색
	 * 1. 공백 제거·소문자로 맞춘 검색어가 비면 빈 목록
	 * 2. 이름·별칭이 정확히 일치 → 앞부분 일치 → 포함 순, 같은 순위는 지식 있는 종목·이름 짧은 순
	 * 3. 최대 20개 반환
	 */
	public List<Qualification> search(String query) {
		String key = normalize(query);
		if (key.isEmpty()) {
			return List.of();
		}
		var ranked = new ArrayList<Map.Entry<Integer, Qualification>>();
		for (var item : qualifications) {
			int rank = rank(item, key);
			if (rank < 3) {
				ranked.add(Map.entry(rank, item));
			}
		}
		return ranked.stream()
				.sorted(Comparator.<Map.Entry<Integer, Qualification>>comparingInt(Map.Entry::getKey)
						.thenComparing(entry -> !knowledgeByCode.containsKey(entry.getValue().code()))
						.thenComparingInt(entry -> entry.getValue().name().length()))
				.limit(SEARCH_LIMIT)
				.map(Map.Entry::getValue)
				.toList();
	}

	/** 1. 이름과 별칭 중 가장 좋은 일치 순위 (0 정확, 1 앞부분, 2 포함, 3 불일치) */
	private int rank(Qualification item, String key) {
		int best = 3;
		var names = new ArrayList<String>();
		names.add(item.name());
		names.addAll(item.aliases());
		for (var name : names) {
			String value = normalize(name);
			int rank = value.equals(key) ? 0 : value.startsWith(key) ? 1 : value.contains(key) ? 2 : 3;
			best = Math.min(best, rank);
		}
		return best;
	}

	/** 1. 비교용 문자열: 공백 제거, 소문자 */
	public static String normalize(String value) {
		return value == null ? "" : value.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
	}

	// ------------------------------------------------------------
	// 3. 생성 재료 조회
	// ------------------------------------------------------------

	/** 1. 종목 코드로 목록 항목 조회 */
	public Optional<Qualification> qualification(String code) {
		return Optional.ofNullable(code == null ? null : qualificationsByCode.get(code));
	}

	/** 1. 종목 코드로 사람이 정리한 시험 지식 조회 */
	public Optional<Knowledge> knowledge(String code) {
		return Optional.ofNullable(code == null ? null : knowledgeByCode.get(code));
	}

	/**
	 * 시험일에 맞는 출제기준 판
	 * 1. 시험일이 있으면 그 날짜를 적용 기간에 포함하는 판
	 * 2. 시험일이 없거나 맞는 판이 없으면 가장 최근 판 (앞으로 치를 시험 기준)
	 */
	public Optional<Edition> edition(String code, LocalDate examDate) {
		return knowledge(code).map(knowledge -> knowledge.editions().stream()
				.filter(edition -> examDate != null && edition.covers(examDate))
				.findFirst()
				.orElseGet(() -> knowledge.editions().stream()
						.max(Comparator.comparing(Edition::effectiveFrom)).orElseThrow()));
	}

	/** 1. 에이전트 맞춤(시험 지식 있음) 종목 여부 */
	public boolean agentReady(String code) {
		return code != null && knowledgeByCode.containsKey(code);
	}

	/** 1. 학습 방식 조회, 없으면 IllegalStateException */
	public Profile profile(String code) {
		var profile = profiles.get(code);
		if (profile == null) {
			throw new IllegalStateException("학습 방식 없음: " + code);
		}
		return profile;
	}
}
