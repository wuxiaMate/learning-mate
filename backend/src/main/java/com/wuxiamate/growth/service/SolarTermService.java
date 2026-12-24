package com.wuxiamate.growth.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.client.SolarTermClient;
import com.wuxiamate.growth.dao.SolarTermDao;
import com.wuxiamate.growth.dao.SolarTermDao.Row;
import com.wuxiamate.growth.dao.SolarTermDao.Source;
import com.wuxiamate.growth.enums.SolarTerm;

import lombok.RequiredArgsConstructor;

/** 한국 날짜의 절기 확인과 연도별 절기 날짜 갱신 */
@Service
@RequiredArgsConstructor
public class SolarTermService {
	private static final int NEXT_YEAR_FETCH_MONTH = 12;

	private final SolarTermDao solarTermDao;
	private final SolarTermClient solarTermClient;
	private final TransactionTemplate transactionTemplate;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 절기 확인
	// ------------------------------------------------------------

	/**
	 * 1. 저장된 절기 날짜와 같으면 해당 절기 반환
	 * 2. 그 해 절기를 아직 저장하지 않았으면 태양 황경 계산값으로 판정
	 */
	public Optional<SolarTerm> on(LocalDate date) {
		var stored = solarTermDao.find(date);
		if (stored.isPresent() || solarTermDao.existsBetween(yearStart(date.getYear()), yearStart(date.getYear() + 1))) {
			return stored;
		}
		return SolarTermCalculator.on(date);
	}

	// ------------------------------------------------------------
	// 2. 절기 날짜 갱신
	// ------------------------------------------------------------

	/**
	 * 필요한 연도의 절기 갱신
	 * 1. 올해는 항상, 다음 해는 12월 1일부터 대상
	 * 2. 연도별로 갱신하고 절기 여부나 종류가 바뀐 날짜를 모아 반환
	 */
	public Set<LocalDate> refresh() {
		LocalDate today = appTime.today();
		var changed = new TreeSet<>(refresh(today.getYear()));
		if (today.getMonthValue() >= NEXT_YEAR_FETCH_MONTH) {
			changed.addAll(refresh(today.getYear() + 1));
		}
		return changed;
	}

	/**
	 * 한 연도의 절기 갱신
	 * 1. 이미 공공데이터로 채운 연도면 요청하지 않음
	 * 2. 공공데이터를 받으면 그 해 절기를 모두 교체
	 * 3. 받지 못했으면 비어 있을 때만 계산값으로 채우고 다음 실행에서 다시 시도
	 * 4. 이전 판정과 달라진 날짜 반환, 저장된 값이 없던 해는 계산값과 비교
	 */
	private Set<LocalDate> refresh(int year) {
		var stored = solarTermDao.findBetween(yearStart(year), yearStart(year + 1));
		if (!stored.isEmpty() && stored.stream().allMatch(row -> row.source() == Source.KASI)) {
			return Set.of();
		}
		var fetched = solarTermClient.fetch(year);
		if (fetched.isEmpty()) {
			if (stored.isEmpty()) {
				replace(year, SolarTermCalculator.of(year), Source.CALC);
			}
			return Set.of();
		}
		replace(year, fetched.get(), Source.KASI);
		var before = stored.isEmpty() ? rows(SolarTermCalculator.of(year), Source.KASI)
				: stored.stream().map(row -> Row.of(row.date(), row.term(), Source.KASI)).toList();
		var after = rows(fetched.get(), Source.KASI);
		var changed = new TreeSet<LocalDate>();
		before.stream().filter(row -> !after.contains(row)).forEach(row -> changed.add(row.date()));
		after.stream().filter(row -> !before.contains(row)).forEach(row -> changed.add(row.date()));
		return changed;
	}

	/** 1. 한 트랜잭션에서 그 해 절기를 지우고 새 값으로 저장 */
	private void replace(int year, SortedMap<LocalDate, SolarTerm> terms, Source source) {
		transactionTemplate.executeWithoutResult(status -> {
			solarTermDao.deleteBetween(yearStart(year), yearStart(year + 1));
			solarTermDao.insertAll(rows(terms, source), appTime.now());
		});
	}

	private static List<Row> rows(SortedMap<LocalDate, SolarTerm> terms, Source source) {
		var rows = new ArrayList<Row>();
		terms.forEach((date, term) -> rows.add(Row.of(date, term, source)));
		return rows;
	}

	private static LocalDate yearStart(int year) {
		return LocalDate.of(year, 1, 1);
	}
}
