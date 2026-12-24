package com.wuxiamate.growth.client;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.wuxiamate.growth.enums.SolarTerm;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** 공공데이터포털의 한국천문연구원 특일 정보에서 연도별 24절기 날짜를 받는 클라이언트 */
@Slf4j
@Component
public class SolarTermClient {
	private static final String PATH = "/B090041/openapi/service/SpcdeInfoService/get24DivisionsInfo";
	private static final Duration TIMEOUT = Duration.ofSeconds(10);

	private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
	private final JsonMapper jsonMapper;
	private final String endpoint;
	private final String serviceKey;

	public SolarTermClient(JsonMapper jsonMapper,
			@Value("${app.solar-terms.endpoint:https://apis.data.go.kr}") String endpoint,
			@Value("${DATA_GO_KR_SERVICE_KEY:}") String serviceKey) {
		this.jsonMapper = jsonMapper;
		this.endpoint = endpoint;
		this.serviceKey = serviceKey.contains("%") ? serviceKey : URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
	}

	/**
	 * 연도별 절기 받기
	 * 1. 서비스 키가 없으면 요청하지 않고 빈 값
	 * 2. 통신 실패, 200이 아닌 응답, 형식 오류면 원인을 기록하고 빈 값 (키가 든 주소는 기록하지 않음)
	 * 3. 해당 연도의 서로 다른 절기 24개가 모두 있을 때만 날짜순으로 반환
	 */
	public Optional<SortedMap<LocalDate, SolarTerm>> fetch(int year) {
		if (serviceKey.isBlank()) {
			return Optional.empty();
		}
		try {
			var request = HttpRequest.newBuilder(URI.create(endpoint + PATH + "?ServiceKey=" + serviceKey
					+ "&solYear=" + year + "&numOfRows=30&_type=json")).timeout(TIMEOUT).build();
			var response = client.send(request, HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() != 200) {
				log.warn("24절기 받기 실패 (year={}, status={})", year, response.statusCode());
				return Optional.empty();
			}
			var terms = parse(response.body(), year);
			if (terms.size() != SolarTerm.values().length
					|| EnumSet.copyOf(terms.values()).size() != SolarTerm.values().length) {
				log.warn("24절기 받기 실패 (year={}, 받은 절기 {}개)", year, terms.size());
				return Optional.empty();
			}
			return Optional.of(terms);
		} catch (InterruptedException failure) {
			Thread.currentThread().interrupt();
			return Optional.empty();
		} catch (IOException | JacksonException | DateTimeException | IllegalArgumentException failure) {
			log.warn("24절기 받기 실패 (year={}, {})", year, failure.getClass().getSimpleName());
			return Optional.empty();
		}
	}

	/** 1. 항목의 날짜(yyyyMMdd)와 절기 이름을 읽어 요청한 연도의 것만 반환 */
	private SortedMap<LocalDate, SolarTerm> parse(String body, int year) {
		var terms = new TreeMap<LocalDate, SolarTerm>();
		for (var item : jsonMapper.readTree(body).path("response").path("body").path("items").path("item")) {
			var date = LocalDate.parse(item.path("locdate").asString(), DateTimeFormatter.BASIC_ISO_DATE);
			if (date.getYear() == year) {
				terms.put(date, SolarTerm.ofName(item.path("dateName").asString().strip()));
			}
		}
		return terms;
	}
}
