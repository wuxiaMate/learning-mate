# BackendApplicationTests.java

Flyway 적용 후 전체 테이블 수와 ShedLock 테이블 생성을 확인한다. [원본 파일](../../../backend/src/test/java/com/wuxiamate/BackendApplicationTests.java)

```java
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
class BackendApplicationTests {

// ... 기존 구현 생략

// 추가 또는 수정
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
```
