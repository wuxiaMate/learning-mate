package com.wuxiamate.global.time;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * 현재 시각·한국 날짜 계산 도구
 * - 저장·비교용 시각은 Instant(UTC), "오늘"·날짜 경계는 서비스 시간대(app.zone) 기준
 * - Instant.now()·LocalDate.now() 대신 사용 → 테스트에서 Clock.fixed로 시각 고정 가능
 * - 날짜 계산을 이 클래스에 모은 이유: DB 시각은 UTC라 기능마다 따로 계산하면 UTC 날짜로 잘못 계산하기 쉬움
 */
@Component
@RequiredArgsConstructor
public class AppTime {

    private final Clock clock;
    private final ZoneId zone;

    // 현재 시각 (UTC)
    public Instant now() {
        return clock.instant();
    }

    // 서비스 시간대 기준 오늘 날짜
    // - 예: UTC 12-04 15:30 → 한국 12-05 00:30 → 12-05
    // - 사용처(예정): 가입 시 하루 목표 적용일, 하루 목표 변경, 다가오는 시험·D-Day, 연속 수련일
    public LocalDate today() {
        return dateAt(clock.instant());
    }
    
    /** 1. 서비스 시간대 기준 현재 시각 (날짜 제외) */
    public LocalTime timeOfDay() {
        return LocalTime.ofInstant(clock.instant(), zone);
    }

    /**
     * 시간 축 위의 한 시점을 서비스 시간대(Asia/Seoul) 기준 달력 날짜로 변환
     * */ 
    public LocalDate dateAt(Instant instant) {
        return LocalDate.ofInstant(instant, zone);
    }

    /** 1. 주어진 시점을 서비스 시간대의 시각으로 변환 (날짜 제외) */
    public LocalTime timeAt(Instant instant) {
        return LocalTime.ofInstant(instant, zone);
    }

    /**
     * 1. 주어진 시각을 서비스 시간대의 날짜로 변환
     * 2. 해당 날짜가 속한 주의 월요일 반환
     */
    public LocalDate weekStartAt(Instant instant) {
        return dateAt(instant).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** 1. 서비스 지역의 날짜와 시각을 저장·비교용 UTC 시각으로 변환 */
    public Instant atTime(LocalDate date, LocalTime time) {
        return date.atTime(time).atZone(zone).toInstant();
    }

    // 서비스 시간대 기준 하루의 UTC 범위 [그날 0시, 다음 날 0시)
    // - 조회 조건: started_at >= from AND started_at < to
    // - 예: 12-05 → [12-04T15:00Z, 12-05T15:00Z)
    // - 사용처(예정): 오늘 순공·오늘 얻은 내공, 수련록 그날 목록, 랭킹 "오늘" 기간
    public DayRange dayRange(LocalDate date) {
        Instant from = date.atStartOfDay(zone).toInstant();
        Instant to = date.plusDays(1).atStartOfDay(zone).toInstant();
        return new DayRange(from, to);
    }

    // 하루 범위 (from 포함, to 미포함)
    public record DayRange(Instant from, Instant to) {
    }
}
