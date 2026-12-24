package com.wuxiamate.studyagent.service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

/**
 * 국가자격 종목의 회차별 필기(1차)·실기(2차) 접수·시험·합격 발표 일정
 * - 공공데이터 API(국가기술자격 종목별 시험정보)에서 받음
 * - 정보처리기사는 키가 없거나 실패하면 큐넷 표를 대신 읽음
 * - ANNOUNCED: 두 곳에 아직 없는 2027년 일정 (공단 공고 제2026-195호)
 * - 실기는 기사 공통 실기 기간 대신 정보처리기사 필답형 시행일 사용
 * - 실기 합격 발표는 중앙채점 종목 기준인 2차 발표일 사용
 */
@Slf4j
@Service
public class InformationExamSchedule {
	/** 한 회차의 필기(1) 또는 실기(2) 일정. start·end는 시험 기간, 접수·발표일은 없으면 null */
	public record Period(String round, int stage, LocalDate registerStart, LocalDate registerEnd,
			LocalDate start, LocalDate end, LocalDate passDate) {}

	public record Schedule(List<Period> periods, boolean unavailable) {}

	private static final String API = "http://openapi.q-net.or.kr/api/service/rest/InquiryTestInformationNTQSVC/getJMList?numOfRows=100&jmCd=%s&serviceKey=%s";
	private static final String INFORMATION_CODE = StudyMethodService.TARGET_CODE;
	private static final URI SOURCE = URI.create("https://www.q-net.or.kr/crf005.do?id=crf00503s02&gSite=Q&gId=&jmCd=1320&jmInfoDivCcd=B0&seriesCd=3");
	private static final Pattern ITEM = Pattern.compile("(?s)<item>(.*?)</item>");
	private static final Pattern ROW = Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr>");
	private static final Pattern CELL = Pattern.compile("(?is)<td\\b[^>]*>(.*?)</td>");
	private static final Pattern DATE = Pattern.compile("\\d{4}\\.\\d{2}\\.\\d{2}");
	private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
	private static final List<Period> ANNOUNCED = List.of(
			announced("2027년 정기 기사 1회", 1, "2027-01-18", "2027-01-21", "2027-02-12", "2027-03-02", "2027-03-10"),
			announced("2027년 정기 기사 2회", 1, "2027-04-12", "2027-04-15", "2027-05-07", "2027-05-26", "2027-06-02"),
			announced("2027년 정기 기사 3회", 1, "2027-07-20", "2027-07-23", "2027-08-13", "2027-09-01", "2027-09-08"),
			announced("2027년 정기 기사 1회", 2, "2027-03-22", "2027-03-25", "2027-04-18", "2027-04-18", "2027-06-11"),
			announced("2027년 정기 기사 2회", 2, "2027-06-15", "2027-06-18", "2027-07-10", "2027-07-10", "2027-09-10"),
			announced("2027년 정기 기사 3회", 2, "2027-09-21", "2027-09-24", "2027-11-06", "2027-11-06", "2027-12-31"));

	/** 1. 공고문의 날짜 문자열을 일정으로 변환 */
	private static Period announced(String round, int stage, String registerStart, String registerEnd,
			String start, String end, String passDate) {
		return new Period(round, stage, LocalDate.parse(registerStart), LocalDate.parse(registerEnd),
				LocalDate.parse(start), LocalDate.parse(end), LocalDate.parse(passDate));
	}

	/** 응답 본문을 일정으로 해석 */
	private interface Parser {
		List<Period> apply(String body) throws IOException;
	}

	private record Cached(Schedule schedule, Instant expires) {}

	private final Map<String, Cached> cache = new ConcurrentHashMap<>();
	private final String serviceKey;

	/** 1. 공공데이터 키는 이미 인코딩된 값이면 그대로, 아니면 인코딩해서 보관 */
	public InformationExamSchedule(@Value("${DATA_GO_KR_SERVICE_KEY:}") String serviceKey) {
		this.serviceKey = serviceKey.contains("%") ? serviceKey : URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
	}

	/** 1. 정보처리기사의 회차별 일정 */
	public Schedule get() {
		return get(INFORMATION_CODE);
	}

	/** 1. 종목의 회차별 일정, 유효한 캐시가 있으면 그대로 반환 (성공 6시간, 실패 1분) */
	public Schedule get(String code) {
		return cache.compute(code, (key, saved) -> saved != null && Instant.now().isBefore(saved.expires()) ? saved
				: refresh(key, saved)).schedule();
	}

	/**
	 * 종목의 일정 새로 받기
	 * 1. 공공데이터 API 조회, 정보처리기사는 받은 일정이 없으면 큐넷 표 조회
	 * 2. 실패하면 마지막 일정을 unavailable=true로 반환
	 * 3. 정보처리기사는 같은 회차·단계의 공고 일정을 받은 값으로 교체
	 */
	private Cached refresh(String code, Cached saved) {
		boolean information = INFORMATION_CODE.equals(code);
		var periods = serviceKey.isBlank() ? null
				: fetch("공공데이터 " + code, URI.create(API.formatted(code, serviceKey)), InformationExamSchedule::parseApi);
		if (information && (periods == null || periods.isEmpty())) {
			periods = fetch("큐넷", SOURCE, InformationExamSchedule::parse);
		}
		if (periods == null || information && periods.isEmpty()) {
			var last = saved != null ? saved.schedule().periods() : information ? ANNOUNCED : List.<Period>of();
			return new Cached(new Schedule(last, true), Instant.now().plusSeconds(60));
		}
		return new Cached(new Schedule(information ? withAnnounced(periods) : periods, false),
				Instant.now().plus(Duration.ofHours(6)));
	}

	/** 1. 공고 일정에 받은 일정을 덮어씀, 2027년 실기가 하루가 아닌 공통 기간이면 공고의 필답형 시행일 유지 */
	private static List<Period> withAnnounced(List<Period> periods) {
		var combined = new ArrayList<>(ANNOUNCED);
		for (Period period : periods) {
			if (period.stage() == 2 && period.start().getYear() == 2027
					&& !period.start().equals(period.end())) continue;
			combined.removeIf(p -> p.stage() == period.stage() && p.round().equals(period.round()));
			combined.add(period);
		}
		return List.copyOf(combined);
	}

	/** 1. 일정을 받아 해석, 통신·형식 오류면 원인을 기록하고 null (키가 든 주소는 기록하지 않음) */
	private List<Period> fetch(String name, URI uri, Parser parser) {
		try {
			var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(6)).build();
			var response = client.send(request, HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() == 200) {
				var periods = parser.apply(response.body());
				log.info("시험 일정 받기 ({}, {}건)", name, periods.size());
				return periods;
			}
			log.warn("시험 일정 받기 실패 ({}, status={})", name, response.statusCode());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (IOException | DateTimeException e) {
			log.warn("시험 일정 받기 실패 ({}, {})", name, e.getClass().getSimpleName());
		}
		return null;
	}

	/** 1. 공공데이터 응답의 회차마다 필기·실기 일정으로 변환, 시험일이 없는 단계는 제외 */
	static List<Period> parseApi(String xml) throws IOException {
		if (!xml.contains("<resultCode>00</resultCode>")) throw new IOException("공공데이터 오류 응답");
		var result = new ArrayList<Period>();
		var items = ITEM.matcher(xml);
		while (items.find()) {
			String item = items.group(1);
			String round = value(item, "implplannm");
			if (round == null) continue;
			for (int stage = 1; stage <= 2; stage++) {
				String prefix = stage == 1 ? "doc" : "prac";
				var start = day(item, prefix + "examstartdt");
				var end = day(item, prefix + "examenddt");
				if (start == null) continue;
				result.add(new Period(round, stage, day(item, prefix + "regstartdt"), day(item, prefix + "regenddt"),
						start, end == null ? start : end, day(item, stage == 1 ? "docpassdt" : "pracpassstartdt")));
			}
		}
		return List.copyOf(result);
	}

	/** 1. 태그 하나의 값, 없거나 비었으면 null */
	private static String value(String item, String tag) {
		var found = Pattern.compile("<" + tag + ">([^<]+)</" + tag + ">").matcher(item);
		return found.find() && !found.group(1).isBlank() ? found.group(1).strip() : null;
	}

	/** 1. 'yyyyMMdd' 태그 값을 날짜로 변환, 없으면 null */
	private static LocalDate day(String item, String tag) {
		String text = value(item, tag);
		return text == null ? null : LocalDate.parse(text, DateTimeFormatter.BASIC_ISO_DATE);
	}

	/**
	 * 큐넷 일정 표 해석
	 * 1. 주석을 지우고 '○○○○년 … 기사 … 회'로 시작하는 7칸 행만 사용
	 * 2. 칸 순서: 구분, 필기 접수·시험·발표, 실기 접수·시험·발표
	 * 3. 접수 칸은 뒤에 붙는 빈자리 접수를 빼고 앞의 정규 접수 기간만 사용
	 * 4. 시험일이 없는 단계는 제외, 접수·발표일이 없으면 null
	 */
	static List<Period> parse(String html) {
		var result = new ArrayList<Period>();
		var rows = ROW.matcher(html.replaceAll("(?s)<!--.*?-->", ""));
		while (rows.find()) {
			var cells = CELL.matcher(rows.group(1)).results()
					.map(m -> m.group(1).replaceAll("<[^>]+>", " ").strip()).toList();
			if (cells.size() != 7 || !cells.get(0).matches("\\d{4}년.*기사.*회")) continue;
			for (int stage = 1; stage <= 2; stage++) {
				var register = dates(cells.get(stage * 3 - 2));
				var exam = dates(cells.get(stage * 3 - 1));
				var pass = dates(cells.get(stage * 3));
				if (exam.isEmpty()) continue;
				result.add(new Period(cells.get(0), stage,
						register.isEmpty() ? null : register.getFirst(),
						register.isEmpty() ? null : register.get(Math.min(1, register.size() - 1)),
						exam.getFirst(), exam.getLast(), pass.isEmpty() ? null : pass.getLast()));
			}
		}
		return List.copyOf(result);
	}

	/** 1. 칸 안의 'yyyy.MM.dd' 날짜를 나온 순서대로 반환 */
	private static List<LocalDate> dates(String cell) {
		return DATE.matcher(cell).results().map(m -> LocalDate.parse(m.group().replace('.', '-'))).toList();
	}
}
