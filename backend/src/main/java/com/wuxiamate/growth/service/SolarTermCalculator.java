package com.wuxiamate.growth.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import com.wuxiamate.growth.enums.SolarTerm;

/** 태양 황경으로 24절기 날짜를 계산하는 규칙 (저정밀 태양 위치식, 오차 약 15분). 화면의 lib/solarTerms.js와 같은 식 */
final class SolarTermCalculator {
	private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
	private static final double DEGREES_PER_TERM = 15;
	private static final double UNIX_EPOCH_JULIAN_DAY = 2_440_587.5;
	private static final double J2000_JULIAN_DAY = 2_451_545;
	private static final double SECONDS_PER_DAY = 86_400;

	private SolarTermCalculator() {
	}

	/**
	 * 한국 날짜에 든 절기
	 * 1. 그날 0시와 다음 날 0시의 태양 황경 계산
	 * 2. 하루 사이 15도 경계를 넘으면 해당 절기, 넘지 않으면 빈 값
	 */
	static Optional<SolarTerm> on(LocalDate date) {
		double from = longitude(date.atStartOfDay(KOREA).toInstant());
		double to = longitude(date.plusDays(1).atStartOfDay(KOREA).toInstant());
		if (to < from) {
			to += 360;
		}
		double boundary = Math.ceil(from / DEGREES_PER_TERM) * DEGREES_PER_TERM;
		if (boundary > to || boundary == from) {
			return Optional.empty();
		}
		var terms = SolarTerm.values();
		return Optional.of(terms[(int) (boundary / DEGREES_PER_TERM) % terms.length]);
	}

	/** 1. 해당 연도의 모든 날짜를 순회해 절기 24개를 날짜순으로 반환 */
	static SortedMap<LocalDate, SolarTerm> of(int year) {
		var terms = new TreeMap<LocalDate, SolarTerm>();
		LocalDate.of(year, 1, 1).datesUntil(LocalDate.of(year + 1, 1, 1))
				.forEach(date -> on(date).ifPresent(term -> terms.put(date, term)));
		return terms;
	}

	/**
	 * 태양 겉보기 황경(도)
	 * 1. J2000 기준 경과일 계산
	 * 2. 평균 황경과 평균 근점이각으로 중심차 보정
	 * 3. 0~360도로 정규화
	 */
	private static double longitude(Instant time) {
		double days = time.getEpochSecond() / SECONDS_PER_DAY + UNIX_EPOCH_JULIAN_DAY - J2000_JULIAN_DAY;
		double mean = 280.46 + 0.9856474 * days;
		double anomaly = Math.toRadians(357.528 + 0.9856003 * days);
		double longitude = mean + 1.915 * Math.sin(anomaly) + 0.02 * Math.sin(2 * anomaly);
		return ((longitude % 360) + 360) % 360;
	}
}
