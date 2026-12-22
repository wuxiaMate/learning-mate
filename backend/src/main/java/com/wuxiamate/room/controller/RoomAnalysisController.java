package com.wuxiamate.room.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.room.websocket.RoomSignalHandler;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 내부 Python 분석 서비스에서 받은 판정을 해당 수련방 참가자에게 전송한다. */
@RestController
public class RoomAnalysisController {
	private final RoomSignalHandler signals;
	private final byte[] authorization;

	public RoomAnalysisController(RoomSignalHandler signals, @Value("${ROOM_ANALYSIS_SECRET:}") String secret) {
		this.signals = signals;
		this.authorization = secret.length() < 32 ? new byte[0] : ("Bearer " + secret).getBytes(StandardCharsets.UTF_8);
	}

	@PostMapping("/internal/room-analysis")
	public ResponseEntity<Void> receive(@RequestHeader(value = "Authorization", defaultValue = "") String token,
			@Valid @RequestBody Analysis result) {
		// Python 워커와 공유한 별도 비밀값으로 분석 콜백을 인증한다.
		if (authorization.length == 0 || !MessageDigest.isEqual(authorization, token.getBytes(StandardCharsets.UTF_8))) {
			return ResponseEntity.status(401).build();
		}
		boolean delivered = signals.sendAnalysis(result.roomId(), result.memberId(), result.mediaIdentity(), result.trackSid(),
				result.presence().name(), result.usingPhone(),
				result.attention() == null ? Attention.UNKNOWN.name() : result.attention().name(), result.observedAt());
		return delivered ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
	}

	public record Analysis(@NotNull UUID roomId, @NotNull UUID memberId, @NotBlank @Size(max = 73) String mediaIdentity,
			@NotBlank @Size(max = 64) @Pattern(regexp = "TR_[a-zA-Z0-9]+") String trackSid,
			@NotNull Presence presence, boolean usingPhone, Attention attention, @NotNull Instant observedAt) {
	}

	public enum Presence { PRESENT, NOT_VISIBLE, UNKNOWN }

	/** 집중, 엎드림, 눈 감음, 판정 불가. 이 값을 보내지 않는 워커의 결과는 판정 불가로 전달한다. */
	public enum Attention { FOCUSED, HEAD_DOWN, EYES_CLOSED, UNKNOWN }
}
