package com.wuxiamate.studyagent.client;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.wuxiamate.studyagent.service.StudyMethod;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 루프백의 학습 에이전트 Python 서버에 강의 검색·안내 문구·공부법 조사·커리큘럼 초안·추가 학습자료·PDF를 요청한다. */
@Slf4j
@Component
public class StudyAgentClient {

	/** 유튜브 영상 한 건 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Video(String videoId, String title, String channelTitle, int durationSeconds, long viewCount) {
	}

	/** 과목 하나의 검색 결과. 영상은 조회수순 (status: FOUND·NONE·FAILED) */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record LectureResult(String subject, String query, String status, List<Video> videos) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record LectureResults(List<LectureResult> lectures) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record Videos(List<Video> videos) {
	}

	/** 출력 전용 프롬프트가 쓴 안내 문구 (검증 전 외부 입력으로 취급) */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record GuideDraft(String weekGoal, List<Item> items) {

		@JsonIgnoreProperties(ignoreUnknown = true)
		public record Item(String slotId, String focus, List<String> todo, String check) {
		}
	}

	/** 학습자의 바람대로 정한 단원 순서 (검증 전 외부 입력으로 취급) */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record OrderDraft(List<String> keys, String reason) {
	}

	/** 공부법 조사 결과 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Research(StudyMethod.Content method, List<StudyMethod.Source> sources, String promptVersion) {
	}

	/** 추가 학습자료. steps는 단원 자료와 같은 단계와 블록 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Extra(String title, JsonNode steps, String promptVersion) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record Printed(byte[] pdf) {
	}

	private final JsonMapper jsonMapper;
	private final boolean configured;
	private final RestClient lectureWorker;
	private final RestClient writingWorker;
	private final RestClient researchWorker;
	private final RestClient extraWorker;

	/** 1. 내부 토큰이 32자 이상일 때만 사용, 연결 2초, 읽기 제한은 강의 8초·글쓰기와 PDF 40초·추가 자료 100초·조사 5분 */
	public StudyAgentClient(JsonMapper jsonMapper,
			@Value("${STUDY_AGENT_WORKER_URL:http://127.0.0.1:8097}") String endpoint,
			@Value("${STUDY_AGENT_INTERNAL_TOKEN:}") String token) {
		this.jsonMapper = jsonMapper;
		configured = token.length() >= 32;
		var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
				.followRedirects(HttpClient.Redirect.NEVER).build();
		lectureWorker = worker(client, endpoint, token, Duration.ofSeconds(8));
		writingWorker = worker(client, endpoint, token, Duration.ofSeconds(40));
		researchWorker = worker(client, endpoint, token, Duration.ofMinutes(5));
		extraWorker = worker(client, endpoint, token, Duration.ofSeconds(100));
	}

	private static RestClient worker(HttpClient client, String endpoint, String token, Duration timeout) {
		var factory = new JdkClientHttpRequestFactory(client);
		factory.setReadTimeout(timeout);
		return RestClient.builder().baseUrl(endpoint).requestFactory(factory)
				.defaultHeader("Authorization", "Bearer " + token).build();
	}

	/** 1. 시험 지식이 없는 시험의 커리큘럼 초안 */
	public Optional<AgentDraft> plan(Map<String, Object> payload) {
		return post(writingWorker, "/curricula", payload, AgentDraft.class);
	}

	/** 1. 과목별 유튜브 강의 검색, 서버에 연결하지 못하면 빈 목록 */
	public List<LectureResult> lectures(List<String> examNames, List<Map<String, String>> subjects) {
		return post(lectureWorker, "/lectures", Map.of("examNames", examNames, "subjects", subjects),
				LectureResults.class).map(LectureResults::lectures).orElse(List.of());
	}

	/** 1. 저장한 영상의 최신 정보, 결과에 없는 영상은 삭제·비공개된 것 (호출 실패는 빈 Optional) */
	public Optional<List<Video>> videos(List<String> videoIds) {
		return post(lectureWorker, "/lectures", Map.of("videoIds", videoIds), Videos.class).map(Videos::videos);
	}

	/** 1. 확정된 계획의 안내 문구 */
	public Optional<GuideDraft> guides(Map<String, Object> payload) {
		return post(writingWorker, "/guides", payload, GuideDraft.class);
	}

	/** 1. 학습자의 바람대로 바꾼 단원 순서 */
	public Optional<OrderDraft> order(Map<String, Object> payload) {
		return post(writingWorker, "/orders", payload, OrderDraft.class);
	}

	/** 1. 구글 글 조사와 공부법 판단 (예약 작업에서만 호출) */
	public Optional<Research> research(Map<String, Object> payload) {
		return post(researchWorker, "/research", payload, Research.class);
	}

	/** 1. 모르는 개념의 추가 학습자료 (오래 걸려 요청 스레드에서 부르지 않음) */
	public Optional<Extra> extra(Map<String, Object> payload) {
		return post(extraWorker, "/extras", payload, Extra.class);
	}

	/** 1. 학습 자료의 단계(steps)나 문제(questions)를 인쇄한 PDF */
	public Optional<byte[]> pdf(Map<String, Object> payload) {
		return post(writingWorker, "/pdf", payload, Printed.class).map(Printed::pdf);
	}

	/**
	 * Python 서버 호출
	 * 1. 토큰 미설정이면 빈 결과
	 * 2. JSON 바이트로 직렬화해 Content-Length와 함께 전송 (서버가 chunked 본문을 받지 않음)
	 * 3. 서버 꺼짐·시간 초과·오류 응답·형식 오류면 원인 종류만 기록하고 빈 결과
	 */
	private <T> Optional<T> post(RestClient worker, String path, Map<String, Object> payload, Class<T> type) {
		if (!configured) {
			return Optional.empty();
		}
		try {
			byte[] body = jsonMapper.writeValueAsBytes(payload);
			return Optional.ofNullable(worker.post().uri(path).contentType(MediaType.APPLICATION_JSON)
					.contentLength(body.length).body(body).retrieve().body(type));
		} catch (RestClientException | JacksonException exception) {
			log.warn("학습 에이전트 서버 호출 실패 ({}): {}", path, exception.getClass().getSimpleName());
			return Optional.empty();
		}
	}
}
