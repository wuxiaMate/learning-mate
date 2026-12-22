package com.wuxiamate.studyagent.service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog;
import com.wuxiamate.studyagent.client.StudyAgentClient;
import com.wuxiamate.studyagent.service.StudyQuestionService.Level;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 단원의 추가 학습자료를 사용자별로 저장한다. 개념집은 AI로 만들고 문제지는 문제은행에서 뽑는다. */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudyExtraService {

	private static final String TARGET_CODE = StudyMethodService.TARGET_CODE;
	// 서버가 꺼져 끝나지 못한 요청은 이 시간이 지나면 실패로 본다. (AI 응답 제한 100초보다 길게)
	private static final Duration STALE = Duration.ofMinutes(3);
	private static final int REFERENCES = 3;

	private final JdbcTemplate jdbcTemplate;
	private final JsonMapper jsonMapper;
	private final AppTime appTime;
	private final StudyAgentCatalog studyAgentCatalog;
	private final StudyAgentClient studyAgentClient;
	private final StudyAgentLimiter studyAgentLimiter;
	private final StudyQuestionService studyQuestionService;
	private final StudyMaterialService studyMaterialService;

	/** 추가 자료의 종류 (개념집, 문제지) */
	public enum Kind {
		CONCEPT, QUESTIONS
	}

	/** 문제지 요청 */
	public record QuestionRequest(int stage, @NotNull @Size(max = 40) String unitKey, @NotNull Level level) {
	}

	/** 개념집 요청. step은 단원 자료에서 어려웠던 내용의 순서(0부터), 고르지 않으면 null */
	public record Request(int stage, @NotNull @Size(max = 40) String unitKey, @Min(0) Integer step,
			@NotBlank @Size(max = 200) String question) {
	}

	/** 추가 자료 하나 (status: CREATING·READY·FAILED). steps는 개념집의 단계나 문제지의 문제이고 목록에서는 null */
	public record Extra(UUID id, int stage, String unitKey, Kind kind, String question, String status, String title,
			JsonNode steps) {
	}

	/** 참고할 단원 자료의 단계 */
	private record Source(String unitKey, String unit, int index, JsonNode step) {
	}

	// ------------------------------------------------------------
	// 1. 조회
	// ------------------------------------------------------------

	/** 1. 단원에서 내가 만든 자료를 최신순으로 반환, unitKey가 null이면 필기나 실기의 모든 단원 */
	public List<Extra> list(UUID userId, int stage, String unitKey) {
		return jdbcTemplate.query("""
				SELECT id, stage, unit_key, kind, question, title, NULL AS steps,
				    IF(status='CREATING' AND created_at < ?, 'FAILED', status) AS status
				FROM study_extras
				WHERE user_id=? AND target_code=? AND stage=? AND edition_from=? AND (? IS NULL OR unit_key=?)
				ORDER BY created_at DESC, id
				""", (rs, index) -> extra(rs), StudyMethodService.utc(appTime.now().minus(STALE)), userId.toString(),
				TARGET_CODE, stage, edition(), unitKey, unitKey);
	}

	/** 1. 다 만든 내 자료 반환, 없거나 다른 사람의 자료면 404 NOT_FOUND */
	public Extra get(UUID userId, UUID id) {
		return jdbcTemplate.query("""
				SELECT id, stage, unit_key, kind, question, title, steps, status FROM study_extras
				WHERE id=? AND user_id=? AND status='READY'
				""", (rs, index) -> extra(rs), id.toString(), userId.toString()).stream().findFirst()
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

	private Extra extra(ResultSet rs) throws SQLException {
		String steps = rs.getString("steps");
		return new Extra(UUID.fromString(rs.getString("id")), rs.getInt("stage"), rs.getString("unit_key"),
				Kind.valueOf(rs.getString("kind")), rs.getString("question"), rs.getString("status"), rs.getString("title"),
				steps == null ? null : jsonMapper.readTree(steps));
	}

	/** 1. 다 만든 내 자료를 PDF로 인쇄, 없으면 404 NOT_FOUND, 인쇄에 실패하면 502 STUDY_PDF_FAILED */
	public StudyMaterialService.Pdf pdf(UUID userId, UUID id) {
		var extra = get(userId, id);
		String exam = StudyMaterialService.exam(extra.stage());
		if (extra.kind() == Kind.QUESTIONS) {
			return studyMaterialService.print(extra.title(), extra.stage(), List.of(exam + " · " + extra.steps().size() + "문제",
					"정답과 해설은 맨 뒤에 있어요. 기출 유형을 따라 AI가 새로 만든 문제예요."), "questions", extra.steps());
		}
		return studyMaterialService.print(extra.title(), extra.stage(), List.of(exam + " 추가 개념집",
				"정답과 해설은 맨 뒤에 있어요. AI가 만든 자료라 틀린 내용이 있을 수 있어요."), "steps", extra.steps());
	}

	// ------------------------------------------------------------
	// 2. 만들기
	// ------------------------------------------------------------

	/**
	 * 문제지 만들기 (AI와 하루 요청 한도를 쓰지 않음)
	 * 1. 문제은행이 없는 단원이면 400 VALIDATION_FAILED
	 * 2. 단원 문제지와 이전 추가 문제지에 없던 문제부터 10개를 뽑아 바로 저장
	 */
	public Extra createQuestions(UUID userId, QuestionRequest request) {
		int stage = request.stage();
		String unitKey = request.unitKey();
		if (!studyQuestionService.exists(stage, unitKey)) throw new BusinessException(ErrorCode.VALIDATION_FAILED);

		var used = new ArrayList<String>();
		studyQuestionService.sheet(userId, stage, unitKey).forEach(question -> used.add(question.path("id").asString()));
		var levels = new ArrayList<String>();
		jdbcTemplate.query("""
				SELECT level, JSON_EXTRACT(steps, '$[*].id') AS ids FROM study_extras
				WHERE user_id=? AND target_code=? AND stage=? AND edition_from=? AND unit_key=? AND kind='QUESTIONS'
				""", rs -> {
			levels.add(rs.getString("level"));
			for (JsonNode id : jsonMapper.readTree(rs.getString("ids"))) used.add(id.asString());
		}, userId.toString(), TARGET_CODE, stage, edition(), unitKey);

		var questions = studyQuestionService.extra(stage, unitKey, request.level(), used);
		var unit = studyMaterialService.overview(stage).stream().flatMap(subject -> subject.units().stream())
				.filter(found -> found.unitKey().equals(unitKey)).findFirst().orElseThrow();
		String title = "%s 추가 문제 · 난이도 %s %d회".formatted(unit.name(), request.level().label,
				Collections.frequency(levels, request.level().name()) + 1);
		var id = UUID.randomUUID();
		jdbcTemplate.update("""
				INSERT INTO study_extras(id, user_id, target_code, stage, edition_from, unit_key, kind, level, question,
				    status, title, steps, created_at)
				VALUES (?, ?, ?, ?, ?, ?, 'QUESTIONS', ?, '', 'READY', ?, ?, ?)
				""", id.toString(), userId.toString(), TARGET_CODE, stage, edition(), unitKey, request.level().name(), title,
				jsonMapper.writeValueAsString(questions), StudyMethodService.utc(appTime.now()));
		return new Extra(id, stage, unitKey, Kind.QUESTIONS, "", "READY", title, null);
	}

	/**
	 * 개념집 만들기 시작
	 * 1. 자료가 없는 단원이거나 없는 단계면 400 VALIDATION_FAILED
	 * 2. 하루 요청 한도 초과면 429 STUDY_AGENT_LIMIT
	 * 3. 이 단원의 실패한 요청을 지우고 '만드는 중'으로 저장한 뒤 바로 반환
	 * 4. AI 호출은 요청과 별도로 이어서 실행 (창을 닫아도 계속 만듦)
	 */
	public Extra create(UUID userId, Request request) {
		var sources = sources(request.stage());
		var unit = sources.stream().filter(source -> source.unitKey().equals(request.unitKey())).toList();
		if (unit.isEmpty() || request.step() != null && request.step() >= unit.size()) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		studyAgentLimiter.consume(userId);

		var now = appTime.now();
		var id = UUID.randomUUID();
		String question = request.question().strip();
		jdbcTemplate.update("""
				DELETE FROM study_extras WHERE user_id=? AND target_code=? AND stage=? AND edition_from=? AND unit_key=?
				    AND (status='FAILED' OR status='CREATING' AND created_at < ?)
				""", userId.toString(), TARGET_CODE, request.stage(), edition(), request.unitKey(),
				StudyMethodService.utc(now.minus(STALE)));
		jdbcTemplate.update("""
				INSERT INTO study_extras(id, user_id, target_code, stage, edition_from, unit_key, question, created_at)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?)
				""", id.toString(), userId.toString(), TARGET_CODE, request.stage(), edition(), request.unitKey(),
				question, StudyMethodService.utc(now));

		var chosen = request.step() == null ? null : unit.get(request.step());
		var references = references(sources, unit, chosen, question);
		var payload = Map.<String, Object>of(
				"exam", StudyMaterialService.exam(request.stage()),
				"unit", unit.getFirst().unit(), "question", question,
				"topic", chosen == null ? "" : chosen.step().path("title").asString(),
				"titles", unit.stream().map(source -> source.step().path("title").asString()).toList(),
				"references", references.stream().map(source -> Map.of("unit", source.unit(),
						"title", source.step().path("title").asString(), "blocks", source.step().path("blocks"))).toList());
		Thread.ofVirtual().name("study-extra").start(() -> generate(id, payload));
		return new Extra(id, request.stage(), request.unitKey(), Kind.CONCEPT, question, "CREATING", null, null);
	}

	/** 1. AI 결과가 있으면 READY로 저장, 실패하면 이유와 관계없이 FAILED로 표시 */
	private void generate(UUID id, Map<String, Object> payload) {
		try {
			var found = studyAgentClient.extra(payload)
					.filter(extra -> extra.title() != null && extra.steps() != null && !extra.steps().isEmpty());
			if (found.isPresent()) {
				jdbcTemplate.update("UPDATE study_extras SET status='READY', title=?, steps=?, prompt_version=? WHERE id=?",
						found.get().title(), jsonMapper.writeValueAsString(found.get().steps()),
						found.get().promptVersion(), id.toString());
				return;
			}
		} catch (RuntimeException exception) {
			log.warn("추가 학습자료 저장 실패: {}", exception.getClass().getSimpleName());
		}
		jdbcTemplate.update("UPDATE study_extras SET status='FAILED' WHERE id=?", id.toString());
	}

	// ------------------------------------------------------------
	// 3. 참고할 자료 고르기
	// ------------------------------------------------------------

	private LocalDate edition() {
		return studyAgentCatalog.edition(TARGET_CODE, null).orElseThrow().effectiveFrom();
	}

	private List<Source> sources(int stage) {
		var sources = new ArrayList<Source>();
		jdbcTemplate.query("""
				SELECT unit_key, unit_name, steps FROM study_materials
				WHERE target_code=? AND stage=? AND edition_from=? ORDER BY unit_key
				""", rs -> {
			int index = 0;
			for (JsonNode step : jsonMapper.readTree(rs.getString("steps"))) {
				sources.add(new Source(rs.getString("unit_key"), rs.getString("unit_name"), index++, step));
			}
		}, TARGET_CODE, stage, edition());
		return sources;
	}

	/**
	 * 질문과 가까운 단계 고르기
	 * 1. 질문을 두 글자씩 나눠 단계의 제목과 본문에 든 조각을 셈 (드문 조각일수록, 제목에 있을수록 큰 점수)
	 * 2. 사용자가 고른 단계를 맨 앞에 두고 점수가 높은 순서로 최대 3개
	 * 3. 고른 단계도 겹치는 글자도 없으면 이 단원의 첫 단계 사용
	 */
	private static List<Source> references(List<Source> sources, List<Source> unit, Source chosen, String question) {
		var pieces = pieces(question);
		var titles = new HashMap<Source, Set<String>>();
		var bodies = new HashMap<Source, Set<String>>();
		var counts = new HashMap<String, Integer>();
		for (Source source : sources) {
			titles.put(source, pieces(source.step().path("title").asString()));
			bodies.put(source, pieces(source.step().toString()));
			pieces.stream().filter(bodies.get(source)::contains).forEach(piece -> counts.merge(piece, 1, Integer::sum));
		}
		var scores = new HashMap<Source, Double>();
		for (Source source : sources) {
			scores.put(source, pieces.stream().filter(bodies.get(source)::contains)
					.mapToDouble(piece -> Math.log((double) sources.size() / counts.get(piece))
							* (titles.get(source).contains(piece) ? 3 : 1)).sum());
		}
		var found = new ArrayList<Source>();
		if (chosen != null) found.add(chosen);
		sources.stream().filter(source -> source != chosen && scores.get(source) > 0)
				.sorted(Comparator.comparing(scores::get, Comparator.reverseOrder()))
				.limit(REFERENCES - found.size()).forEach(found::add);
		return found.isEmpty() ? List.of(unit.getFirst()) : found;
	}

	private static Set<String> pieces(String text) {
		var pieces = new TreeSet<String>();
		for (String word : text.toLowerCase(Locale.ROOT).split("[^0-9a-z가-힣]+")) {
			for (int i = 0; i + 2 <= word.length(); i++) pieces.add(word.substring(i, i + 2));
		}
		return pieces;
	}
}
