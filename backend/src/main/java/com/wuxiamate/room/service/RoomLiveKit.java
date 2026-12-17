package com.wuxiamate.room.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/** 방 소켓에서 검증한 참가자에게 LiveKit 접속 권한을 발급한다. */
@Component
public class RoomLiveKit {
	private static final Logger log = LoggerFactory.getLogger(RoomLiveKit.class);
	private static final Base64.Encoder BASE64 = Base64.getUrlEncoder().withoutPadding();
	private final JsonMapper json = JsonMapper.builder().build();
	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
	private final String url;
	private final String apiUrl;
	private final String key;
	private final String secret;
	private final String recordingDirectory;

	public RoomLiveKit(@Value("${LIVEKIT_PUBLIC_URL:}") String url,
			@Value("${LIVEKIT_API_URL:}") String apiUrl, @Value("${LIVEKIT_API_KEY:}") String key,
			@Value("${LIVEKIT_API_SECRET:}") String secret,
			@Value("${ROOM_RECORDING_DIR:}") String recordingDirectory) {
		this.url = url;
		this.apiUrl = apiUrl;
		this.key = key;
		this.secret = secret;
		this.recordingDirectory = recordingDirectory;
		if (enabled() && (apiUrl.isBlank() || key.isBlank() || secret.length() < 32)) {
			throw new IllegalArgumentException("LiveKit requires an API URL, key and secret");
		}
	}

	public boolean enabled() {
		return !url.isBlank();
	}

	public Map<String, Object> connection(UUID roomId, String identity, boolean cameraAllowed) {
		// 카메라 공유에 동의한 멤버에게만 카메라 트랙 발행 권한을 준다.
		var grant = Map.of("room", roomName(roomId), "roomJoin", true, "canSubscribe", true,
				"canPublish", cameraAllowed, "canPublishSources", cameraAllowed ? List.of("camera") : List.of(),
				"canPublishData", false);
		return Map.of("url", url, "token", token(identity, grant), "canPublish", cameraAllowed);
	}

	public void remove(UUID roomId, String identity) {
		if (!enabled()) return;
		String room = roomName(roomId);
		request("RoomService/RemoveParticipant", Map.of("room", room, "roomAdmin", true),
				Map.of("room", room, "identity", identity), Duration.ofSeconds(4), true);
	}

	public void restrictToViewing(UUID roomId, String identity) {
		request("RoomService/UpdateParticipant", Map.of("room", roomName(roomId), "roomAdmin", true),
				Map.of("room", roomName(roomId), "identity", identity,
						"permission", Map.of("canSubscribe", true, "canPublish", false, "canPublishData", false)),
				Duration.ofSeconds(4), true);
	}

	public void record(UUID roomId, String identity, String trackSid) {
		if (recordingDirectory.isBlank()) return;
		String room = roomName(roomId);
		String file = recordingDirectory.replaceFirst("/+$", "") + "/" + roomId + "/" + trackSid;
		// 브라우저가 보낸 SID가 이 멤버가 발행한 카메라 트랙과 일치할 때 녹화를 요청한다.
		request("RoomService/GetParticipant", Map.of("room", room, "roomAdmin", true),
				Map.of("room", room, "identity", identity), Duration.ofSeconds(4), true).thenAccept(response -> {
					if (response.statusCode() != 200) return;
					for (var track : json.readTree(response.body()).path("tracks")) {
						if (trackSid.equals(track.path("sid").asText()) && "CAMERA".equals(track.path("source").asText())) {
							request("Egress/StartTrackEgress", Map.of("roomRecord", true),
									Map.of("roomName", room, "trackId", trackSid,
											"file", Map.of("filepath", file, "disableManifest", true)), Duration.ofSeconds(15), false);
							return;
						}
					}
				}).exceptionally(failure -> {
					log.warn("Could not verify the camera track in room {}", roomId);
					return null;
				});
	}

	private CompletableFuture<HttpResponse<String>> request(String method, Map<String, ?> grant, Map<String, ?> body,
			Duration timeout, boolean ignoreNotFound) {
		var request = HttpRequest.newBuilder(URI.create(apiUrl).resolve("/twirp/livekit." + method))
				.timeout(timeout)
				.header("Content-Type", "application/json")
				.header("Authorization", "Bearer " + token("learningmate", grant))
				.POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
				.build();
		return http.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, failure) -> {
			if (failure != null || response.statusCode() >= 400 && !(ignoreNotFound && response.statusCode() == 404)) {
				log.warn("LiveKit request {} failed ({})", method,
						failure == null ? response.statusCode() : failure.getClass().getSimpleName());
			}
		});
	}

	private String roomName(UUID roomId) {
		return "training-" + roomId;
	}

	private String token(String identity, Map<String, ?> video) {
		long now = Instant.now().getEpochSecond();
		var claims = Map.of("iss", key, "sub", identity, "nbf", now - 5, "exp", now + 60, "video", video);
		String payload = BASE64.encodeToString(json.writeValueAsBytes(Map.of("alg", "HS256", "typ", "JWT")))
				+ "." + BASE64.encodeToString(json.writeValueAsBytes(claims));
		try {
			Mac hmac = Mac.getInstance("HmacSHA256");
			hmac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
			return payload + "." + BASE64.encodeToString(hmac.doFinal(payload.getBytes(StandardCharsets.US_ASCII)));
		} catch (GeneralSecurityException exception) {
			throw new IllegalStateException("Cannot sign a LiveKit token", exception);
		}
	}
}
