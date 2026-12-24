package com.wuxiamate.sobaek;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.dao.RoomDao.RoomRow;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** 사용자의 실제 방 권한과 앱의 이동 목록을 소백 내부 서비스 경계에서 검사한다. */
@Slf4j
@Component
public class GuideClient {

	private static final Set<String> PANELS = Set.of("schedule", "study-agent", "stats", "prepare", "breathing",
			"records", "record-search", "taxonomy-edit", "exam-edit", "together", "together-create", "together-room",
			"ranking", "settings", "growth", "quests", "story");
	private static final Map<String, String> SCREEN_CONTEXT = Map.ofEntries(
			Map.entry("schedule", "수련 일정"), Map.entry("schedule-day", "하루 일정"),
			Map.entry("exam-edit", "시험 등록"), Map.entry("taxonomy", "과목과 시험"),
			Map.entry("taxonomy-edit", "과목 등록"), Map.entry("prepare", "폐관 준비"),
			Map.entry("breathing", "운기 조식"), Map.entry("records", "수련록"),
			Map.entry("record-search", "기록 찾기"), Map.entry("record-detail", "수련 상세"),
			Map.entry("stats", "순공 통계"), Map.entry("settings", "설정"),
			Map.entry("together", "문파"), Map.entry("together-room", "합동 수련방"),
			Map.entry("together-notice", "방 소개와 공지"), Map.entry("study-agent", "학습 에이전트"));
	private static final Set<String> REPLIES = Set.of("guide", "clarify", "greeting", "unsupported",
			"unknown", "out_of_scope", "blocked");

	private final RoomDao rooms;
	private final JsonMapper jsonMapper;
	private final RestClient worker;
	private final boolean configured;

	/** 내부 서비스 요청은 짧게 연결하고, 리디렉션을 따라 인증 정보를 보내지 않는다. */
	public GuideClient(RoomDao rooms, JsonMapper jsonMapper,
			@Value("${SOBAEK_WORKER_URL:http://127.0.0.1:8096}") String endpoint,
			@Value("${SOBAEK_INTERNAL_TOKEN:}") String token) {
		this.rooms = rooms;
		this.jsonMapper = jsonMapper;
		configured = token.length() >= 32;
		var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
		var factory = new JdkClientHttpRequestFactory(client);
		factory.setReadTimeout(Duration.ofSeconds(28));
		worker = RestClient.builder().baseUrl(endpoint).requestFactory(factory)
				.defaultHeader("Authorization", "Bearer " + token).build();
	}

	/**
	 * 소백 서버가 꺼져 있거나 제때 올바른 답을 주지 못하면 낱말 안내로 대신 답변
	 * 방 ID는 조회에만 사용한다. 가입과 방장 여부는 로그인 사용자 기준으로 다시 읽는다.
	 * 본문은 JSON 바이트로 직렬화해 Content-Length와 함께 보낸다 (소백 서버가 chunked 본문을 받지 않음).
	 */
	public Answer ask(UUID userId, GuideController.Prompt prompt) {
		if (!configured) {
			return KeywordGuide.answer(prompt.question());
		}
		RoomRow room = verifiedRoom(userId, prompt.roomId());
		var state = new HashMap<String, Object>();
		if (prompt.panel() != null && SCREEN_CONTEXT.containsKey(prompt.panel())) {
			state.put("current", prompt.panel());
		}
		if (prompt.previousPanel() != null && SCREEN_CONTEXT.containsKey(prompt.previousPanel())) {
			state.put("previous", SCREEN_CONTEXT.get(prompt.previousPanel()));
		}
		if (room != null) {
			state.put("room", true);
			state.put("owner", userId.equals(room.hostId()));
		}
		try {
			byte[] body = jsonMapper.writeValueAsBytes(
					new WorkerPrompt(prompt.question().strip(), prompt.previousQuestion(), state));
			var result = worker.post().uri("/guide").contentType(MediaType.APPLICATION_JSON)
					.contentLength(body.length).body(body).retrieve().body(WorkerReply.class);
			if (result == null || result.type() == null || !REPLIES.contains(result.type())
					|| result.text() == null || result.text().isBlank() || result.text().length() > 600) {
				log.warn("소백 답변 형식 오류, 낱말 안내로 대체");
				return KeywordGuide.answer(prompt.question());
			}
			var navigation = "guide".equals(result.type()) ? destination(result.destination(), room) : null;
			return new Answer(result.type(), result.text(), navigation);
		} catch (RestClientException | JacksonException exception) {
			log.warn("소백 응답 실패, 낱말 안내로 대체 ({})", exception.getClass().getSimpleName());
			return KeywordGuide.answer(prompt.question());
		}
	}

	/** 대상 방을 특정할 수 있고 현재 가입 상태가 확인될 때만 접근 문맥을 만든다. */
	private RoomRow verifiedRoom(UUID userId, UUID requestedRoom) {
		UUID roomId = requestedRoom;
		if (roomId == null) {
			// 여러 방에 들어가 있으면 특정할 수 없으므로 한 곳일 때만 사용한다.
			var ids = rooms.findPresentRoomIds(userId);
			if (ids.isEmpty()) ids = rooms.findActiveRoomIds(userId);
			if (ids.size() == 1) roomId = ids.getFirst();
		}
		if (roomId == null || rooms.findMember(roomId, userId).isEmpty()) return null;
		return rooms.findRoom(roomId).filter(room -> "OPEN".equals(room.status())).orElse(null);
	}

	/** 이동 옵션은 등록된 값만 만들고 방 화면에는 DB에서 확인한 ID만 붙인다. */
	static Destination destination(String value, RoomRow room) {
		return switch (Objects.toString(value, "")) {
			case "taxonomy, tab=subjects" -> new Destination("taxonomy", "subjects", false, null);
			case "taxonomy, tab=exams" -> new Destination("taxonomy", "exams", false, null);
			case "together, directory=true" -> new Destination("together", null, true, null);
			case "together-room" -> room == null ? null : new Destination(value, null, false, room.id());
			default -> PANELS.contains(Objects.toString(value, ""))
					? new Destination(value, null, false, null) : null;
		};
	}

	private record WorkerPrompt(String question, String previousQuestion, Map<String, Object> state) {
	}

	private record WorkerReply(String type, String text, String destination) {
	}

	public record Answer(String type, String text, Destination navigation) {
	}

	public record Destination(String panel, String tab, boolean directory, UUID roomId) {
	}
}
