package com.wuxiamate.studyagent.service;

import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Edition;
import com.wuxiamate.studyagent.client.StudyAgentClient;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 단원별 학습 자료를 DB에 저장하고 계획의 단원 번호(unitKey)로 찾는다. */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudyMaterialService implements ApplicationRunner {

	private static final String TARGET_CODE = StudyMethodService.TARGET_CODE;

	private final JdbcTemplate jdbcTemplate;
	private final JsonMapper jsonMapper;
	private final ResourcePatternResolver resolver;
	private final StudyAgentCatalog studyAgentCatalog;
	private final StudyQuestionService studyQuestionService;
	private final StudyAgentClient studyAgentClient;

	/** 자료 파일 하나 (과목 하나의 단원들) */
	record MaterialFile(String targetCode, int stage, LocalDate editionFrom, String subject, List<Unit> units) {
	}

	record Unit(String name, JsonNode steps) {
	}

	/** 단원 하나의 자료. steps는 화면이 그대로 그리는 단계와 블록 */
	public record Material(String unitKey, String unitName, JsonNode steps) {
	}

	/** 자료실의 과목과 단원 */
	public record SubjectUnits(String code, String name, List<UnitSummary> units) {
	}

	/** 단원과 자료의 단계 수 (아직 만들지 않은 단원은 0), 내려받을 자료 PDF와 기출 유형 문제가 있는지, 내가 완료한 부분 */
	public record UnitSummary(String unitKey, String name, int steps, boolean pdf, boolean questions,
			List<StudyCompletionService.Part> done) {

		UnitSummary withDone(List<StudyCompletionService.Part> parts) {
			return new UnitSummary(unitKey, name, steps, pdf, questions, parts);
		}
	}

	/** 내려받을 PDF와 저장할 파일 이름 */
	public record Pdf(String fileName, Resource file) {
	}

	// ------------------------------------------------------------
	// 1. 저장
	// ------------------------------------------------------------

	/** 1. 서버를 켤 때 classpath의 자료 파일을 모두 저장 */
	@Override
	@Transactional
	public void run(ApplicationArguments args) throws IOException {
		for (var resource : resolver.getResources("classpath*:studyagent/materials/*.json")) {
			save(jsonMapper.readValue(resource.getContentAsByteArray(), MaterialFile.class));
		}
	}

	/**
	 * 자료 저장
	 * 1. 시험 지식의 과목에서 단원 이름의 순서를 찾아 unitKey 결정 (StudyRoadmap.units와 같은 규칙)
	 * 2. 시험 지식에 없는 판·단원이거나 단계가 비면 IllegalArgumentException
	 * 3. 이미 있는 단원은 내용만 교체
	 */
	void save(MaterialFile file) {
		var subject = studyAgentCatalog.edition(file.targetCode(), file.editionFrom())
				.filter(edition -> edition.effectiveFrom().equals(file.editionFrom()))
				.map(Edition::stages).filter(stages -> file.stage() >= 1 && file.stage() <= stages.size())
				.flatMap(stages -> stages.get(file.stage() - 1).subjects().stream()
						.filter(s -> s.code().equals(file.subject())).findFirst())
				.orElseThrow(() -> new IllegalArgumentException("시험 지식에 없는 학습 자료: " + file.targetCode() + " "
						+ file.editionFrom() + " " + file.subject()));
		for (Unit unit : file.units()) {
			int index = subject.topics().indexOf(unit.name());
			Assert.isTrue(index >= 0, "시험 지식에 없는 단원: " + unit.name());
			Assert.isTrue(unit.steps() != null && unit.steps().isArray() && !unit.steps().isEmpty(),
					"단계가 없는 학습 자료: " + unit.name());
			jdbcTemplate.update("""
					INSERT INTO study_materials(target_code, stage, edition_from, unit_key, unit_name, steps)
					VALUES (?, ?, ?, ?, ?, ?)
					ON DUPLICATE KEY UPDATE unit_name=VALUES(unit_name), steps=VALUES(steps)
					""", file.targetCode(), file.stage(), file.editionFrom(), subject.code() + "-" + index, unit.name(),
					jsonMapper.writeValueAsString(unit.steps()));
		}
		log.info("학습 자료 저장 완료 ({} {}, 단원 {}개)", file.targetCode(), subject.name(), file.units().size());
	}

	// ------------------------------------------------------------
	// 2. 조회
	// ------------------------------------------------------------

	/**
	 * 자료실에 보여 줄 과목과 단원 전체
	 * 1. 단계가 필기(1)·실기(2)가 아니면 VALIDATION_FAILED
	 * 2. 최신 출제기준 판의 단원 순서대로, 자료의 단계 수를 함께 반환 (내가 완료한 부분은 StudyCompletionService가 채움)
	 */
	@Transactional(readOnly = true)
	public List<SubjectUnits> overview(int stage) {
		if (stage != 1 && stage != 2) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		var edition = studyAgentCatalog.edition(TARGET_CODE, null).orElseThrow();
		Map<String, Integer> steps = new HashMap<>();
		jdbcTemplate.query("""
				SELECT unit_key, JSON_LENGTH(steps) AS step_count FROM study_materials
				WHERE target_code=? AND stage=? AND edition_from=?
				""", rs -> {
			steps.put(rs.getString("unit_key"), rs.getInt("step_count"));
		}, TARGET_CODE, stage, edition.effectiveFrom());
		return edition.stages().get(stage - 1).subjects().stream()
				.map(subject -> new SubjectUnits(subject.code(), subject.name(),
						IntStream.range(0, subject.topics().size()).mapToObj(index -> {
							String key = subject.code() + "-" + index;
							return new UnitSummary(key, subject.topics().get(index), steps.getOrDefault(key, 0),
									pdfFile(stage, key).exists(), studyQuestionService.exists(stage, key), List.of());
						}).toList()))
				.toList();
	}

	/** 1. 계획과 같은 최신 출제기준 판에서 단원 자료 조회, 아직 만들지 않은 단원은 빈 값 */
	@Transactional(readOnly = true)
	public Optional<Material> find(int stage, String unitKey) {
		var edition = studyAgentCatalog.edition(TARGET_CODE, null).orElseThrow();
		return jdbcTemplate.query("""
				SELECT unit_key, unit_name, steps FROM study_materials
				WHERE target_code=? AND stage=? AND edition_from=? AND unit_key=?
				""", (rs, index) -> new Material(rs.getString("unit_key"), rs.getString("unit_name"),
				jsonMapper.readTree(rs.getString("steps"))), TARGET_CODE, stage, edition.effectiveFrom(), unitKey)
				.stream().findFirst();
	}

	/**
	 * 단원 학습 자료 PDF
	 * 1. 시험 지식에 있는 단원 번호만 파일 이름으로 사용
	 * 2. 없는 단원이거나 아직 PDF를 만들지 않았으면 빈 값
	 */
	@Transactional(readOnly = true)
	public Optional<Pdf> pdf(int stage, String unitKey) {
		return overview(stage).stream().flatMap(subject -> subject.units().stream())
				.filter(unit -> unit.pdf() && unit.unitKey().equals(unitKey)).findFirst()
				.map(unit -> new Pdf(exam(stage) + " " + unit.name() + ".pdf",
						pdfFile(stage, unitKey)));
	}

	/**
	 * 단원의 기출 유형 문제지 PDF
	 * 1. 문제은행이 없는 단원이면 404 NOT_FOUND
	 * 2. 사용자에게 정해진 20문제를 인쇄, 실패하면 502 STUDY_PDF_FAILED
	 */
	public Pdf questionPdf(UUID userId, int stage, String unitKey) {
		var subject = overview(stage).stream()
				.filter(found -> found.units().stream().anyMatch(unit -> unit.questions() && unit.unitKey().equals(unitKey)))
				.findFirst().orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		String name = subject.units().stream().filter(unit -> unit.unitKey().equals(unitKey)).findFirst().orElseThrow().name();
		var questions = studyQuestionService.sheet(userId, stage, unitKey);
		return print(name + " 기출 유형 문제", stage, List.of(exam(stage) + " · " + subject.name() + " · " + questions.size() + "문제",
				"정답과 해설은 맨 뒤에 있어요. 기출 유형을 따라 AI가 새로 만든 문제예요."), "questions", questions);
	}

	/** 1. 제목·안내 줄과 내용(steps 또는 questions)을 PDF로 인쇄, 실패하면 502 STUDY_PDF_FAILED */
	Pdf print(String title, int stage, List<String> lines, String kind, Object content) {
		byte[] pdf = studyAgentClient.pdf(Map.of("title", title, "lines", lines, kind, content))
				.orElseThrow(() -> new BusinessException(ErrorCode.STUDY_PDF_FAILED));
		return new Pdf(exam(stage) + " " + title + ".pdf", new ByteArrayResource(pdf));
	}

	static String exam(int stage) {
		return "정보처리기사 " + (stage == 1 ? "필기" : "실기");
	}

	/** tools/study-material-pdf/build.py가 만든 파일 */
	private Resource pdfFile(int stage, String unitKey) {
		return resolver.getResource(
				"classpath:studyagent/materials/pdf/%s-%d-%s.pdf".formatted(TARGET_CODE, stage, unitKey));
	}
}
