package com.wuxiamate.global.entity;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

class VersionGuardTest {

    @Test
    void 요청_version이_DB와_같으면_통과() {
        assertThatCode(() -> VersionGuard.check(3, 3)).doesNotThrowAnyException();
    }

    @Test
    void 다른_탭이_먼저_저장해_version이_올라갔으면_409() {
        // 탭 B는 version 3을 보고 수정 요청, 그 사이 탭 A가 저장해 DB는 4
        assertThatThrownBy(() -> VersionGuard.check(4, 3))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).code())
                .isEqualTo(ErrorCode.CONCURRENT_MODIFICATION);
    }
}
