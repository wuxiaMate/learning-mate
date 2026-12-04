package com.wuxiamate.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class ConstraintViolationsTest {

    @Test
    void 감싼_예외_안쪽의_제약_이름을_찾음() {
        // Spring 예외 → Hibernate 예외 → JDBC 예외 순으로 감싼 실제 모양
        var hibernate = new ConstraintViolationException("duplicate", new SQLException("23505"), "uk_users_nickname_lower");
        var spring = new DataIntegrityViolationException("could not execute statement", hibernate);

        assertThat(ConstraintViolations.nameOf(spring)).isEqualTo("uk_users_nickname_lower");
    }

    @Test
    void 제약_위반이_아니면_null() {
        assertThat(ConstraintViolations.nameOf(new IllegalStateException("other"))).isNull();
        assertThat(ConstraintViolations.nameOf(null)).isNull();
    }
}
