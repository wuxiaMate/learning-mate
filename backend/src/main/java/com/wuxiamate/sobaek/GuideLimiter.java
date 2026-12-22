package com.wuxiamate.sobaek;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;

import lombok.RequiredArgsConstructor;

/** 사용자별 소백 질문 수를 메모리에서 세는 제한기 (서버 재시작 시 초기화) */
@Component
@RequiredArgsConstructor
public class GuideLimiter {
	private static final int MAX_QUESTIONS = 10;
	private static final Duration WINDOW = Duration.ofMinutes(1);

	private final Map<UUID, ArrayDeque<Instant>> questions = new ConcurrentHashMap<>();
	private final AppTime appTime;

	/**
	 * 질문 한 번 사용
	 * 1. 1분이 지난 질문 시각 제거
	 * 2. 최근 1분에 이미 10번 물었으면 시각을 남기지 않고 429 TOO_MANY_REQUESTS
	 * 3. 다른 사용자의 오래된 기록을 정리하고 이번 질문 시각 저장
	 */
	public void consume(UUID userId) {
		Instant now = appTime.now();
		Instant expired = now.minus(WINDOW);
		var allowed = new boolean[1];
		questions.compute(userId, (id, previous) -> {
			var recent = previous == null ? new ArrayDeque<Instant>() : previous;
			while (!recent.isEmpty() && !recent.peekFirst().isAfter(expired)) {
				recent.removeFirst();
			}
			allowed[0] = recent.size() < MAX_QUESTIONS;
			if (allowed[0]) {
				recent.addLast(now);
			}
			return recent;
		});
		if (!allowed[0]) {
			throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
		}
		questions.keySet().forEach(id -> questions.computeIfPresent(id,
				(key, recent) -> recent.peekLast().isAfter(expired) ? recent : null));
	}
}
