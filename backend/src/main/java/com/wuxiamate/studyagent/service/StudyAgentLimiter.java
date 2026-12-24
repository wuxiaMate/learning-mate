package com.wuxiamate.studyagent.service;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;

/** 사용자별 하루 학습 에이전트 요청 수를 메모리에서 센다 (서버 재시작 시 초기화). */
@Component
public class StudyAgentLimiter {

	private record Usage(LocalDate date, int count) {
	}

	private final Map<UUID, Usage> usages = new ConcurrentHashMap<>();
	private final AppTime appTime;
	private final int dailyLimit;

	public StudyAgentLimiter(AppTime appTime, @Value("${STUDY_AGENT_DAILY_LIMIT:10}") int dailyLimit) {
		this.appTime = appTime;
		this.dailyLimit = dailyLimit;
	}

	/**
	 * 요청 한 번 사용
	 * 1. 날짜가 바뀌었으면 0회부터 다시 셈
	 * 2. 이미 한도에 닿았으면 429 STUDY_AGENT_LIMIT
	 * 3. 1회 더한 뒤 남은 횟수 반환
	 */
	public int consume(UUID userId) {
		LocalDate today = appTime.today();
		var exceeded = new boolean[1];
		var usage = usages.compute(userId, (id, current) -> {
			int used = current == null || !current.date().equals(today) ? 0 : current.count();
			exceeded[0] = used >= dailyLimit;
			return new Usage(today, exceeded[0] ? used : used + 1);
		});
		if (exceeded[0]) {
			throw new BusinessException(ErrorCode.STUDY_AGENT_LIMIT);
		}
		return dailyLimit - usage.count();
	}
}
