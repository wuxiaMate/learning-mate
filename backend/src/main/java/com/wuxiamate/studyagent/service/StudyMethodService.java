package com.wuxiamate.studyagent.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.KnowledgeStage;
import com.wuxiamate.studyagent.client.StudyAgentClient;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** 시험·종류·공부방법별 공부법 조회와 주 1회 갱신 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudyMethodService {

	static final String TARGET_CODE = "1320";
	private static final Map<String, String> MODES = Map.of("개념", "concept", "모의고사", "mock");
	private static final Duration REFRESH = Duration.ofDays(7);
	// 실패가 이어져도 무료 검색 횟수(월 250회)를 넘지 않게 다시 시도하는 간격을 둔다.
	private static final Duration RETRY = Duration.ofDays(2);

	private final JdbcTemplate jdbcTemplate;
	private final JsonMapper jsonMapper;
	private final AppTime appTime;
	private final StudyAgentCatalog studyAgentCatalog;
	private final StudyAgentClient studyAgentClient;

	/** 1. 저장한 공부법 조회, 아직 조사하지 않았거나 읽을 수 없으면 빈 값 (기본 순서로 계획) */
	public Optional<StudyMethod> find(int stage, String mode) {
		var rows = jdbcTemplate.queryForList("""
				SELECT content, sources FROM study_methods
				WHERE target_code=? AND stage=? AND study_mode=? AND content IS NOT NULL
				""", TARGET_CODE, stage, mode);
		if (rows.isEmpty()) return Optional.empty();
		try {
			return Optional.of(new StudyMethod(
					jsonMapper.readValue(rows.getFirst().get("content").toString(), StudyMethod.Content.class),
					List.of(jsonMapper.readValue(rows.getFirst().get("sources").toString(), StudyMethod.Source[].class))));
		} catch (JacksonException exception) {
			log.warn("저장한 공부법을 읽지 못함 (stage={}, mode={})", stage, mode);
			return Optional.empty();
		}
	}

	/**
	 * 공부법 갱신
	 * 1. 필기·실기 × 개념·모의고사 중 7일이 지난 조합만 조사 (실패한 조합은 2일 뒤 다시 시도)
	 * 2. 성공하면 교체, 실패하면 이전 공부법 유지
	 */
	public void refresh() {
		var knowledge = studyAgentCatalog.knowledge(TARGET_CODE).orElseThrow();
		var stages = studyAgentCatalog.edition(TARGET_CODE, null).orElseThrow().stages();
		for (int seq = 1; seq <= stages.size(); seq++) {
			for (String mode : List.of("개념", "모의고사")) {
				if (due(seq, mode)) research(knowledge.name(), stages.get(seq - 1), seq, mode);
			}
		}
	}

	private boolean due(int stage, String mode) {
		var now = appTime.now();
		return jdbcTemplate.queryForObject("""
				SELECT COUNT(*) FROM study_methods WHERE target_code=? AND stage=? AND study_mode=?
				    AND (researched_at > ? OR attempted_at > ?)
				""", Integer.class, TARGET_CODE, stage, mode, utc(now.minus(REFRESH)), utc(now.minus(RETRY))) == 0;
	}

	private void research(String exam, KnowledgeStage stage, int seq, String mode) {
		var now = utc(appTime.now());
		jdbcTemplate.update("""
				INSERT INTO study_methods(target_code, stage, study_mode, attempted_at) VALUES (?, ?, ?, ?)
				ON DUPLICATE KEY UPDATE attempted_at=VALUES(attempted_at)
				""", TARGET_CODE, seq, mode, now);
		var found = studyAgentClient.research(Map.of(
				"exam", exam, "stage", stage.label(), "mode", mode,
				"folder", TARGET_CODE + "-" + stage.code() + "-" + MODES.get(mode),
				"subjects", stage.subjects().stream()
						.map(s -> Map.of("code", s.code(), "name", s.name(), "topics", s.topics())).toList()));
		if (found.isEmpty() || found.get().method() == null) {
			log.warn("공부법 갱신 실패, 이전 결과 유지 (stage={}, mode={})", seq, mode);
			return;
		}
		jdbcTemplate.update("""
				UPDATE study_methods SET content=?, sources=?, prompt_version=?, researched_at=?
				WHERE target_code=? AND stage=? AND study_mode=?
				""", jsonMapper.writeValueAsString(found.get().method()),
				jsonMapper.writeValueAsString(found.get().sources()), found.get().promptVersion(), now,
				TARGET_CODE, seq, mode);
		log.info("공부법 갱신 완료 (stage={}, mode={}, 글 {}개)", seq, mode, found.get().sources().size());
	}

	/** 1. DB(UTC DATETIME)에 쓰는 시각 */
	static LocalDateTime utc(Instant instant) {
		return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
	}
}
