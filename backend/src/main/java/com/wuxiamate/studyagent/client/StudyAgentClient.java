package com.wuxiamate.studyagent.client;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** 루프백의 학습 에이전트 Python 서버에 커리큘럼 초안을 요청한다. */
@Slf4j
@Component
public class StudyAgentClient {

	private final RestClient worker;
	private final JsonMapper jsonMapper;
	private final boolean configured;

	/** 1. 내부 토큰이 32자 이상일 때만 사용, 연결 2초·읽기 40초, 리디렉션을 따르지 않음 */
	public StudyAgentClient(JsonMapper jsonMapper,
			@Value("${STUDY_AGENT_WORKER_URL:http://127.0.0.1:8097}") String endpoint,
			@Value("${STUDY_AGENT_INTERNAL_TOKEN:}") String token) {
		this.jsonMapper = jsonMapper;
		configured = token.length() >= 32;
		var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
				.followRedirects(HttpClient.Redirect.NEVER).build();
		var factory = new JdkClientHttpRequestFactory(client);
		factory.setReadTimeout(Duration.ofSeconds(40));
		worker = RestClient.builder().baseUrl(endpoint).requestFactory(factory)
				.defaultHeader("Authorization", "Bearer " + token).build();
	}

	/**
	 * 커리큘럼 초안 요청
	 * 1. 토큰 미설정이면 빈 결과 (규칙 기반으로 대체)
	 * 2. 재료를 JSON 바이트로 직렬화해 Content-Length와 함께 전송 (서버가 chunked 본문을 받지 않음)
	 * 3. 서버 꺼짐·시간 초과·오류 응답·형식 오류면 원인 종류만 기록하고 빈 결과
	 */
	public Optional<AgentDraft> plan(Map<String, Object> payload) {
		if (!configured) {
			return Optional.empty();
		}
		try {
			byte[] body = jsonMapper.writeValueAsBytes(payload);
			return Optional.ofNullable(worker.post().uri("/curricula").contentType(MediaType.APPLICATION_JSON)
					.contentLength(body.length).body(body).retrieve().body(AgentDraft.class));
		} catch (RestClientException | JacksonException exception) {
			log.warn("학습 에이전트 서버 호출 실패: {}", exception.getClass().getSimpleName());
			return Optional.empty();
		}
	}
}
