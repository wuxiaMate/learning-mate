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
	private JdbcTemplate jdbc;

	@Test
	void mysqlSchemaLoads() throws SQLException {
		try (var connection = dataSource.getConnection()) {
			assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("MySQL");
			try (var statement = connection.createStatement();
					var result = statement.executeQuery("SELECT COUNT(*) FROM information_schema.tables "
							+ "WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history'")) {
				assertThat(result.next()).isTrue();
				assertThat(result.getInt(1)).isEqualTo(23);
			}
		}
		assertThat(jdbc.queryForObject("""
				SELECT COUNT(*) FROM information_schema.tables
				WHERE table_schema = DATABASE() AND table_name = 'shedlock'
				""", Integer.class)).isEqualTo(1);
	}

	@Test
	@Transactional
	void consentRejectsValuesOutsideBooleanDomain() {
		String userId = UUID.randomUUID().toString();
		jdbc.update("INSERT INTO users (id, nickname) VALUES (?, ?)",
				userId, "약관" + userId.substring(0, 8));

		assertThatThrownBy(() -> jdbc.update("""
				INSERT INTO user_terms_agreements (id, user_id, terms_type, terms_version, agreed, decided_at)
				VALUES (?, ?, 'SERVICE', 'test', 2, CURRENT_TIMESTAMP(6))
				""", UUID.randomUUID().toString(), userId))
				.isInstanceOf(DataAccessException.class)
				.hasRootCauseInstanceOf(SQLException.class)
				.hasStackTraceContaining("ck_user_terms_agreements_agreed_boolean");
	}

}
