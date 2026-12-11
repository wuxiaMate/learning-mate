package com.wuxiamate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles({"local", "test"})
class BackendApplicationTests {

	@Autowired
	private DataSource dataSource;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	/**
	 * 1. 테스트 데이터베이스가 MySQL인지 확인
	 * 2. 현재 스키마에 기존 필수 테이블과 랭킹·퀘스트 보상 테이블이 모두 존재하는지 검증
	 */
	@Test
	void mysqlSchemaLoads() throws SQLException {
		try (var connection = dataSource.getConnection()) {
			assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("MySQL");
		}
		assertThat(jdbcTemplate.queryForList("""
				SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE()
				""", String.class)).contains(
				"SPRING_SESSION", "SPRING_SESSION_ATTRIBUTES", "exam_subjects", "exams",
				"focus_segments", "focus_sessions", "inner_power_ledger", "plan_series", "plans",
				"quest_claims", "ranking_snapshot_runs", "ranking_snapshots", "room_activity_logs",
				"room_members", "room_participations", "session_events", "session_rewards",
				"social_accounts", "study_rooms", "subjects", "user_daily_goals", "user_growth",
				"user_settings", "user_terms_agreements", "users", "shedlock").doesNotContain("room_invites");
		assertThat(jdbcTemplate.queryForList("""
				SELECT column_name FROM information_schema.columns
				WHERE table_schema = DATABASE() AND table_name = 'room_participations'
				""", String.class)).contains("member_id").doesNotContain("invite_id");
	}

	@Test
	@Transactional
	void consentRejectsValuesOutsideBooleanDomain() {
		String userId = UUID.randomUUID().toString();
		jdbcTemplate.update("INSERT INTO users (id, nickname) VALUES (?, ?)",
				userId, "약관" + userId.substring(0, 8));

		assertThatThrownBy(() -> jdbcTemplate.update("""
				INSERT INTO user_terms_agreements (id, user_id, terms_type, terms_version, agreed, decided_at)
				VALUES (?, ?, 'SERVICE', 'test', 2, CURRENT_TIMESTAMP(6))
				""", UUID.randomUUID().toString(), userId))
				.isInstanceOf(DataAccessException.class)
				.hasRootCauseInstanceOf(SQLException.class)
				.hasStackTraceContaining("ck_user_terms_agreements_agreed_boolean");
	}

}
