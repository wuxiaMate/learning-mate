package com.wuxiamate.qualification.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.stereotype.Service;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.qualification.dto.response.QualificationScheduleResponse;
import com.wuxiamate.qualification.dto.response.QualificationScheduleResponse.Stage;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog;
import com.wuxiamate.studyagent.service.InformationExamSchedule;
import com.wuxiamate.studyagent.service.InformationExamSchedule.Period;

import lombok.RequiredArgsConstructor;

/** 국가자격 시험일정 검색. 큐넷 일정을 가져오는 정보처리기사만 지원 */
@Service
@RequiredArgsConstructor
public class QualificationScheduleService {

	private static final String INFORMATION_CODE = "1320";
	private static final int KEYWORD_MAX = 40;
	private final StudyAgentCatalog studyAgentCatalog;
	private final InformationExamSchedule informationExamSchedule;

	// ------------------------------------------------------------
	// 1. 시험일정 검색
	// ------------------------------------------------------------

	/**
	 * 종목·연도별 회차 일정 검색
	 * 1. 앞뒤 공백을 뺀 검색어가 비었거나 40자를 넘으면 400 VALIDATION_FAILED
	 * 2. 종목 목록에서 이름·별칭으로 찾은 결과에 정보처리기사가 없으면 빈 목록
	 * 3. 큐넷 일정에서 해당 연도의 필기·실기를 회차별로 묶어 회차순으로 반환
	 * 4. 해당 연도 일정이 없고 큐넷 조회도 실패한 상태면 502 PUBLIC_DATA_UNAVAILABLE
	 */
	public List<QualificationScheduleResponse> search(String keyword, int year) {
		String term = keyword.strip();
		if (term.isEmpty() || term.codePointCount(0, term.length()) > KEYWORD_MAX) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		var qualification = studyAgentCatalog.search(term).stream()
				.filter(item -> INFORMATION_CODE.equals(item.code()))
				.findFirst();
		if (qualification.isEmpty()) {
			return List.of();
		}
		var schedule = informationExamSchedule.get();
		Map<String, Map<Integer, Period>> rounds = new TreeMap<>();
		for (Period period : schedule.periods()) {
			if (period.round().startsWith(year + "년")) {
				rounds.computeIfAbsent(period.round(), round -> new HashMap<>()).put(period.stage(), period);
			}
		}
		if (rounds.isEmpty() && schedule.unavailable()) {
			throw new BusinessException(ErrorCode.PUBLIC_DATA_UNAVAILABLE);
		}
		String name = qualification.get().name();
		return rounds.entrySet().stream()
				.map(entry -> new QualificationScheduleResponse(
						INFORMATION_CODE + "-" + entry.getKey(), name, entry.getKey(),
						Stage.from(entry.getValue().get(1)), Stage.from(entry.getValue().get(2))))
				.toList();
	}
}
