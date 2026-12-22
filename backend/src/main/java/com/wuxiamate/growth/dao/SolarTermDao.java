package com.wuxiamate.growth.dao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.growth.enums.SolarTerm;

/** 24절기 날짜 저장소 */
@Mapper
public interface SolarTermDao {
	enum Source {
		KASI, CALC
	}

	record Row(LocalDate date, SolarTerm term, String name, Source source) {
		/** 1. 절기의 한글 이름을 함께 담은 행 생성 */
		public static Row of(LocalDate date, SolarTerm term, Source source) {
			return new Row(date, term, term.displayName(), source);
		}
	}

	Optional<SolarTerm> find(@Param("date") LocalDate date);

	boolean existsBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

	/** 1. 시작일 이상·종료일 미만의 절기를 날짜순으로 조회 */
	List<Row> findBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

	int deleteBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

	int insertAll(@Param("rows") List<Row> rows, @Param("fetchedAt") Instant fetchedAt);
}
