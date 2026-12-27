package com.wuxiamate.push.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.push.client.PushClient;
import com.wuxiamate.push.dao.PushSubscriptionDao;
import com.wuxiamate.push.dto.PushMessage;
import com.wuxiamate.push.dto.PushSubscription;

import lombok.RequiredArgsConstructor;

/** 알림을 받을 기기 관리와 사용자별 발송 */
@Service
@RequiredArgsConstructor
public class PushService {

	private static final int MAX_DEVICES = 10;
	private static final PushMessage WELCOME =
			new PushMessage("일정 알림을 켰어요", "일정 시작 10분 전에 알려 드려요.", "alarm-on", null);

	private final PushSubscriptionDao pushSubscriptionDao;
	private final PushClient pushClient;
	private final TransactionTemplate transactionTemplate;
	private final AppTime appTime;

	/** 1. 서버 키가 설정돼 알림을 보낼 수 있는지 확인 */
	public boolean configured() {
		return pushClient.publicKey() != null;
	}

	public String publicKey() {
		return pushClient.publicKey();
	}

	// ------------------------------------------------------------
	// 1. 기기 등록과 해제
	// ------------------------------------------------------------

	/**
	 * 알림 켜기
	 * 1. 서버 키가 없거나 허용하지 않는 주소·키면 400 VALIDATION_FAILED
	 * 2. 기기 저장, 계정마다 최근 10대만 유지
	 * 3. 새로 켠 기기에는 확인 알림 발송, 이미 켠 기기의 재확인이면 보내지 않음
	 */
	public void subscribe(UUID userId, PushSubscription subscription) {
		if (!configured() || !pushClient.accepts(subscription)) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		boolean known = pushSubscriptionDao.existsOwned(userId, subscription.endpoint());
		transactionTemplate.executeWithoutResult(status -> {
			pushSubscriptionDao.upsert(userId, subscription, appTime.now());
			pushSubscriptionDao.deleteOldest(userId, MAX_DEVICES);
		});
		if (!known) deliver(subscription, WELCOME);
	}

	/** 1. 내 기기의 알림 끄기, 이미 꺼져 있어도 성공 */
	public void unsubscribe(UUID userId, String endpoint) {
		pushSubscriptionDao.deleteOwned(userId, endpoint);
	}

	// ------------------------------------------------------------
	// 2. 발송
	// ------------------------------------------------------------

	/**
	 * 사용자의 모든 기기에 발송
	 * 1. 사라진 주소는 기기 목록에서 제거
	 * 2. 한 기기라도 받았거나 받을 기기가 없으면 true, 일시적인 실패만 있으면 false
	 */
	public boolean send(UUID userId, PushMessage message) {
		var results = pushSubscriptionDao.findByUserId(userId).parallelStream()
				.map(subscription -> deliver(subscription, message))
				.toList();
		return results.contains(PushClient.Result.SENT) || !results.contains(PushClient.Result.FAILED);
	}

	private PushClient.Result deliver(PushSubscription subscription, PushMessage message) {
		var result = pushClient.send(subscription, message);
		if (result == PushClient.Result.GONE) pushSubscriptionDao.deleteByEndpoint(subscription.endpoint());
		return result;
	}
}
