package com.wuxiamate.studyagent.service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Subject;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class StudyProgress {
	private final JdbcTemplate jdbcTemplate;
	private final AppTime appTime;
	private final StudyAgentCatalog studyAgentCatalog;

	public record Origin(@NotNull @Min(1) @Max(2) Integer stage,
			@NotNull @Pattern(regexp = "개념|모의고사") String mode,
			@NotBlank @Size(max = 40) String unitKey, @NotNull @Size(max = 600) String detail) {}

	public record Feedback(@NotNull @Pattern(regexp = "AUTO|DONE|RETRY") String outcome,
			@Min(0) @Max(100) Integer score, @Size(max = 12) String weakSubject) {}

	public record Revision(String kind, Instant changedAt, String title, Instant start, Instant end,
			int minutes, String subject, String exam, String color) {}

	public record Entry(UUID planId, String mode, String unitKey, String detail, String outcome, Integer score,
			String weakSubject, long seconds, String status, List<Revision> revisions) {
		public Revision current() { return revisions.getLast(); }
		public boolean edited() { return revisions.stream().anyMatch(r -> "EDIT".equals(r.kind())); }
	}

	public record History(List<Subject> subjects, List<Entry> entries) {}

	private List<Subject> subjects(int stage) {
		if (stage != 1 && stage != 2) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		return studyAgentCatalog.edition("1320", null).orElseThrow().stages().get(stage - 1).subjects();
	}

	// 계획 등록 트랜잭션 안에서만 생성한다. 중복 시간 등으로 실패한 계획은 이력에 남지 않는다.
	public void attach(UUID planId, Origin origin) {
		var units = StudyRoadmap.units(subjects(origin.stage()), origin.mode());
		if (!units.containsKey(origin.unitKey()) && !"general".equals(origin.unitKey())) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		jdbcTemplate.update("""
				INSERT INTO study_plan_progress(plan_id, stage, study_mode, unit_key, instruction)
				VALUES (?, ?, ?, ?, ?)
				""", planId.toString(), origin.stage(), origin.mode(), origin.unitKey(), origin.detail());
		snapshot(planId, "CREATE");
	}

	public void snapshot(UUID planId, String kind) {
		jdbcTemplate.update("""
				INSERT INTO study_plan_revisions
				    (plan_id, version, change_kind, changed_at, title, starts_at, ends_at, target_minutes,
				     subject_name, exam_name, color_key)
				SELECT p.id, p.version, ?, p.updated_at, p.title, p.starts_at, p.ends_at, p.target_minutes,
				       s.name, e.name, p.color_key
				FROM plans p JOIN study_plan_progress a ON a.plan_id=p.id
				LEFT JOIN subjects s ON s.id=p.subject_id AND s.user_id=p.user_id
				LEFT JOIN exams e ON e.id=p.exam_id AND e.user_id=p.user_id
				WHERE p.id=?
				""", kind, planId.toString());
	}

	@Transactional
	public void report(UUID userId, UUID planId, Feedback feedback) {
		var rows = jdbcTemplate.queryForList("""
				SELECT a.stage, a.study_mode FROM plans p JOIN study_plan_progress a ON a.plan_id=p.id
				WHERE p.id=? AND p.user_id=? AND p.deleted_at IS NULL FOR UPDATE
				""", planId.toString(), userId.toString());
		if (rows.isEmpty()) throw new BusinessException(ErrorCode.PLAN_NOT_FOUND);
		var row = rows.getFirst();
		int stage = ((Number) row.get("stage")).intValue();
		if ((feedback.score() != null && !"모의고사".equals(row.get("study_mode")))
				|| (feedback.weakSubject() != null && subjects(stage).stream()
					.noneMatch(s -> s.code().equals(feedback.weakSubject())))) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		jdbcTemplate.update("UPDATE study_plan_progress SET outcome=?, score=?, weak_subject=? WHERE plan_id=?",
				feedback.outcome(), feedback.score(), feedback.weakSubject(), planId.toString());
	}

	private static Instant instant(ResultSet rs, String field) throws SQLException {
		return rs.getObject(field, LocalDateTime.class).toInstant(ZoneOffset.UTC);
	}

	@Transactional(readOnly = true)
	public History history(UUID userId, int stage) {
		var areas = subjects(stage);
		Map<UUID, List<Revision>> revisions = new LinkedHashMap<>();
		jdbcTemplate.query("""
				SELECT r.* FROM plans p JOIN study_plan_progress a ON p.id=a.plan_id
				JOIN study_plan_revisions r ON r.plan_id=p.id
				WHERE p.user_id=? AND p.deleted_at IS NULL AND a.stage=? ORDER BY r.plan_id, r.version
				""", rs -> {
			var id = UUID.fromString(rs.getString("plan_id"));
			revisions.computeIfAbsent(id, k -> new ArrayList<>()).add(new Revision(rs.getString("change_kind"),
					instant(rs, "changed_at"), rs.getString("title"), instant(rs, "starts_at"), instant(rs, "ends_at"),
					rs.getInt("target_minutes"), rs.getString("subject_name"), rs.getString("exam_name"), rs.getString("color_key")));
		}, userId.toString(), stage);
		var now = appTime.now();
		var entries = jdbcTemplate.query("""
				SELECT a.*, p.ends_at, p.target_minutes,
				    (SELECT COALESCE(SUM(f.focus_seconds),0) FROM focus_sessions f
				     WHERE f.user_id=p.user_id AND f.plan_id=p.id AND f.status='ENDED') AS seconds_done,
				    EXISTS(SELECT 1 FROM focus_sessions f WHERE f.plan_id=p.id AND f.user_id=p.user_id
				           AND f.status='ACTIVE') AS running
				FROM plans p JOIN study_plan_progress a ON p.id=a.plan_id
				WHERE p.user_id=? AND p.deleted_at IS NULL AND a.stage=? ORDER BY p.starts_at DESC, p.id DESC
				""", (rs, index) -> {
			var id = UUID.fromString(rs.getString("plan_id"));
			long seconds = rs.getLong("seconds_done");
			String outcome = rs.getString("outcome");
			String status = outcome;
			if ("AUTO".equals(outcome)) {
				if (rs.getBoolean("running")) status = "PENDING";
				else if (seconds >= 60L * rs.getInt("target_minutes") || rs.getObject("score") != null) status = "DONE";
				else status = instant(rs, "ends_at").isAfter(now) ? "PENDING" : "RETRY";
			}
			return new Entry(id, rs.getString("study_mode"), rs.getString("unit_key"), rs.getString("instruction"),
					outcome, rs.getObject("score", Integer.class), rs.getString("weak_subject"), seconds, status, revisions.get(id));
		}, userId.toString(), stage);
		return new History(areas, entries);
	}
}
