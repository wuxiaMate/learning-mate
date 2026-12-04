package com.wuxiamate.global.time;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

/**
 * 한국 날짜 계산 검증
 * - Spring 없이 고정 시계로 직접 생성
 * - 핵심: UTC 15:00~24:00 구간은 UTC 날짜와 한국 날짜가 다름
 */
class AppTimeTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private AppTime at(String utc) {
        return new AppTime(Clock.fixed(Instant.parse(utc), ZoneOffset.UTC), SEOUL);
    }

    @Test
    void now는_고정한_시각_그대로() {
        assertThat(at("2026-12-04T15:30:00Z").now()).isEqualTo(Instant.parse("2026-12-04T15:30:00Z"));
    }

    @Test
    void 한국_자정이_지나면_UTC로는_전날이어도_오늘은_다음_날() {
        // UTC 12-04 15:30 = 한국 12-05 00:30
        assertThat(at("2026-12-04T15:30:00Z").today()).isEqualTo(LocalDate.of(2026, 12, 5));
    }

    @Test
    void 한국_자정_직전이면_오늘은_그날() {
        // UTC 12-04 14:59:59 = 한국 12-04 23:59:59
        assertThat(at("2026-12-04T14:59:59Z").today()).isEqualTo(LocalDate.of(2026, 12, 4));
    }

    @Test
    void 하루_범위는_한국_0시부터_다음_날_0시까지의_UTC() {
        AppTime.DayRange range = at("2026-12-04T00:00:00Z").dayRange(LocalDate.of(2026, 12, 5));

        // 한국 12-05 00:00 = UTC 12-04 15:00, 한국 12-06 00:00 = UTC 12-05 15:00
        assertThat(range.from()).isEqualTo(Instant.parse("2026-12-04T15:00:00Z"));
        assertThat(range.to()).isEqualTo(Instant.parse("2026-12-05T15:00:00Z"));
    }
}
