package com.wuxiamate.studyagent.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog;
import com.wuxiamate.studyagent.service.StudyMaterialService.SubjectUnits;

import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;

/** 단원의 학습 자료와 기출 유형 문제를 완료했다는 표시를 사용자별로 저장한다. */
@Service
@RequiredArgsConstructor
public class StudyCompletionService {

	private static final String TARGET_CODE = StudyMethodService.TARGET_CODE;

	private final JdbcTemplate jdbcTemplate;
	private final AppTime appTime;
	private final StudyAgentCatalog studyAgentCatalog;
	private final StudyMaterialService studyMaterialService;

	/** 완료로 표시하는 부분 (학습 자료, 기출 유형 문제) */
	public enum Part {
		material, questions
	}

	/** 완료 표시(done=true)나 취소(done=false) */
	public record Request(int stage, @NotNull Part part, @NotNull Boolean done) {
	}

	/** 1. 과목·단원 목록에 내가 완료한 부분을 담아 반환 */
	public List<SubjectUnits> overview(UUID userId, int stage) {
		var subjects = studyMaterialService.overview(stage);
		Map<String, List<Part>> done = new HashMap<>();
		jdbcTemplate.query("""
				SELECT unit_key, part FROM study_completions
				WHERE user_id=? AND target_code=? AND stage=? AND edition_from=? ORDER BY unit_key, part
				""", rs -> {
			done.computeIfAbsent(rs.getString("unit_key"), key -> new ArrayList<>()).add(Part.valueOf(rs.getString("part")));
		}, userId.toString(), TARGET_CODE, stage, edition());
		return subjects.stream().map(subject -> new SubjectUnits(subject.code(), subject.name(), subject.units().stream()
				.map(unit -> unit.withDone(done.getOrDefault(unit.unitKey(), List.of()))).toList())).toList();
	}

	/**
	 * 완료 표시와 취소
	 * 1. 자료나 문제가 없는 단원이면 400 VALIDATION_FAILED
	 * 2. 같은 요청을 다시 받아도 결과가 같음 (처음 완료한 시각 유지)
	 */
	public void check(UUID userId, String unitKey, Request request) {
		boolean exists = studyMaterialService.overview(request.stage()).stream()
				.flatMap(subject -> subject.units().stream()).filter(unit -> unit.unitKey().equals(unitKey))
				.anyMatch(unit -> request.part() == Part.material ? unit.steps() > 0 : unit.questions());
		if (!exists) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		if (request.done()) {
			jdbcTemplate.update("""
					INSERT INTO study_completions(user_id, target_code, stage, edition_from, unit_key, part, completed_at)
					VALUES (?, ?, ?, ?, ?, ?, ?)
					ON DUPLICATE KEY UPDATE completed_at=completed_at
					""", userId.toString(), TARGET_CODE, request.stage(), edition(), unitKey, request.part().name(),
					StudyMethodService.utc(appTime.now()));
		} else {
			jdbcTemplate.update("""
					DELETE FROM study_completions
					WHERE user_id=? AND target_code=? AND stage=? AND edition_from=? AND unit_key=? AND part=?
					""", userId.toString(), TARGET_CODE, request.stage(), edition(), unitKey, request.part().name());
		}
	}

	private LocalDate edition() {
		return studyAgentCatalog.edition(TARGET_CODE, null).orElseThrow().effectiveFrom();
	}
}
