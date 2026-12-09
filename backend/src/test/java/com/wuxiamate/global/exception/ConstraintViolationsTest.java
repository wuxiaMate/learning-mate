package com.wuxiamate.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLIntegrityConstraintViolationException;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class ConstraintViolationsTest {

    @Test
    void 감싼_예외_안쪽의_제약_이름을_찾음() {
        var mysql = new SQLIntegrityConstraintViolationException(
                "Duplicate entry 'hwa' for key 'users.uk_users_nickname_lower'", "23000", 1062);
        var spring = new DataIntegrityViolationException("could not execute statement", mysql);

        assertThat(ConstraintViolations.nameOf(spring)).isEqualTo("uk_users_nickname_lower");
    }

    @Test
    void 제약_위반이_아니면_null() {
        assertThat(ConstraintViolations.nameOf(new IllegalStateException("other"))).isNull();
        assertThat(ConstraintViolations.nameOf(null)).isNull();
    }
}
