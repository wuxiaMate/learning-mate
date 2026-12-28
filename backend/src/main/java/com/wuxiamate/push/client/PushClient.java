package com.wuxiamate.push.client;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.push.dto.PushMessage;
import com.wuxiamate.push.dto.PushSubscription;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

/** 브라우저 회사의 푸시 서버로 암호화한 알림 전달 */
@Slf4j
@Component
public class PushClient {

	/** 발송 결과: 전달됨, 더는 쓸 수 없는 주소, 일시적인 실패 */
	public enum Result {
		SENT, GONE, FAILED
	}

	private static final Duration TIMEOUT = Duration.ofSeconds(5);
	private static final Duration TOKEN_LIFETIME = Duration.ofHours(12);
	private static final String KEEP_SECONDS = "600";

	private final String publicKey;
	private final PrivateKey privateKey;
	private final String subject;
	private final List<String> hosts;
	private final JsonMapper jsonMapper;
	private final AppTime appTime;
	private final HttpClient httpClient =
			HttpClient.newBuilder().connectTimeout(TIMEOUT).followRedirects(Redirect.NEVER).build();

	/** 1. 서버 키가 비어 있으면 알림 기능을 끈 채로 시작, 형식이 잘못됐으면 시작 중단 */
	public PushClient(@Value("${VAPID_PUBLIC_KEY:}") String publicKey, @Value("${VAPID_PRIVATE_KEY:}") String privateKey,
			@Value("${VAPID_SUBJECT:https://example.com}") String subject,
			@Value("${app.push.hosts:fcm.googleapis.com,.push.apple.com,.push.services.mozilla.com,.notify.windows.com}")
			List<String> hosts, JsonMapper jsonMapper, AppTime appTime) throws GeneralSecurityException {
		this.publicKey = publicKey;
		this.privateKey = publicKey.isBlank() || privateKey.isBlank() ? null : PushCrypto.privateKey(privateKey);
		this.subject = subject;
		this.hosts = hosts;
		this.jsonMapper = jsonMapper;
		this.appTime = appTime;
	}

	/** 1. 서버 공개 키 반환, 알림을 쓸 수 없으면 null */
	public String publicKey() {
		return privateKey == null ? null : publicKey;
	}

	/**
	 * 등록할 수 있는 기기인지 확인
	 * 1. 정해진 푸시 서버의 https 주소만 허용해 다른 서버로 요청이 나가지 않게 함
	 * 2. 암호화 키 형식 확인
	 */
	public boolean accepts(PushSubscription subscription) {
		try {
			URI uri = URI.create(subscription.endpoint());
			String host = uri.getHost();
			return "https".equals(uri.getScheme()) && host != null && uri.getUserInfo() == null && uri.getPort() == -1
					&& hosts.stream().anyMatch(allowed -> allowed.startsWith(".") ? host.endsWith(allowed) : host.equals(allowed))
					&& PushCrypto.valid(subscription.p256dh(), subscription.auth());
		} catch (IllegalArgumentException exception) {
			return false;
		}
	}

	/**
	 * 알림 한 건 발송
	 * 1. 내용을 기기 키로 암호화하고 서버 서명을 붙여 전달, 기기가 꺼져 있으면 10분만 보관
	 * 2. 2xx는 전달됨, 404·410은 사라진 주소, 나머지 응답과 연결 오류는 일시적인 실패
	 */
	public Result send(PushSubscription subscription, PushMessage message) {
		try {
			URI uri = URI.create(subscription.endpoint());
			byte[] body = PushCrypto.encrypt(jsonMapper.writeValueAsBytes(message), subscription.p256dh(),
					subscription.auth());
			var request = HttpRequest.newBuilder(uri).timeout(TIMEOUT)
					.header("Authorization", PushCrypto.authorization(uri.getScheme() + "://" + uri.getAuthority(), subject,
							appTime.now().plus(TOKEN_LIFETIME), publicKey, privateKey))
					.header("Content-Encoding", "aes128gcm")
					.header("Content-Type", "application/octet-stream")
					.header("TTL", KEEP_SECONDS)
					.header("Urgency", "high")
					.POST(BodyPublishers.ofByteArray(body))
					.build();
			int status = httpClient.send(request, BodyHandlers.discarding()).statusCode();
			if (status / 100 == 2) return Result.SENT;
			if (status == 404 || status == 410) return Result.GONE;
			log.warn("푸시 서버 응답 오류 ({}, HTTP {})", uri.getHost(), status);
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
		} catch (IOException | GeneralSecurityException exception) {
			log.warn("푸시 발송 실패 ({})", exception.getClass().getSimpleName());
		}
		return Result.FAILED;
	}
}
