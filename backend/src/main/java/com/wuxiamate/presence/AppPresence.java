package com.wuxiamate.presence;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.wuxiamate.global.time.AppTime;

import lombok.RequiredArgsConstructor;

/**
 * 회원의 앱 전체 접속 여부
 * - 탭·기기마다 소켓 1개, 하나라도 열려 있으면 접속 중
 * - 저장하지 않고 이 서버의 메모리에만 보관
 */
@Component
@RequiredArgsConstructor
public class AppPresence {
	/** 새로고침처럼 바로 돌아오는 경우 접속이 깜빡이지 않도록 기다리는 시간 */
	private static final long GRACE_SECONDS = 10;

	private final AppTime appTime;
	private final Map<UUID, Set<String>> sockets = new HashMap<>();
	private final Map<UUID, Instant> closing = new HashMap<>();

	/** 1. 소켓이 열려 있거나 끊긴 뒤 유예 시간 안이면 true */
	public synchronized boolean isOnline(UUID userId) {
		return sockets.containsKey(userId) || closing.containsKey(userId);
	}

	/** 1. 새 소켓 등록 후 접속하지 않은 상태에서 바뀐 경우만 true */
	synchronized boolean connect(UUID userId, String socketId) {
		boolean wasOnline = isOnline(userId);
		closing.remove(userId);
		sockets.computeIfAbsent(userId, id -> new HashSet<>()).add(socketId);
		return !wasOnline;
	}

	/** 1. 마지막 소켓이 닫히면 유예 시작, 이미 정리한 소켓은 무시 */
	synchronized void disconnect(UUID userId, String socketId) {
		var open = sockets.get(userId);
		if (open == null || !open.remove(socketId) || !open.isEmpty()) return;
		sockets.remove(userId);
		closing.put(userId, appTime.now().plusSeconds(GRACE_SECONDS));
	}

	/** 1. 유예가 끝난 회원을 미접속으로 바꾸고 식별자 반환 */
	synchronized List<UUID> expireDue() {
		Instant now = appTime.now();
		var expired = closing.entrySet().stream().filter(entry -> !now.isBefore(entry.getValue()))
				.map(Map.Entry::getKey).toList();
		expired.forEach(closing::remove);
		return expired;
	}
}
