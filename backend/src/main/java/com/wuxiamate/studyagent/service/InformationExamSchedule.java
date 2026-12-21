package com.wuxiamate.studyagent.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

/** 큐넷 정보처리기사 시험일정 탭의 회차별 필기·실기 시험 기간. */
@Service
public class InformationExamSchedule {
	public record Period(String round, int stage, LocalDate start, LocalDate end) {}
	public record Schedule(List<Period> periods, boolean unavailable) {}

	private static final URI SOURCE = URI.create("https://www.q-net.or.kr/crf005.do?id=crf00503s02&gSite=Q&gId=&jmCd=1320&jmInfoDivCcd=B0&seriesCd=3");
	private static final Pattern ROW = Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr>");
	private static final Pattern CELL = Pattern.compile("(?is)<td\\b[^>]*>(.*?)</td>");
	private static final Pattern DATE = Pattern.compile("\\d{4}\\.\\d{2}\\.\\d{2}");
	private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
	// 큐넷 공고 제2026-195호 2·5·12·18쪽. 필답형은 기사 전체 실기 기간 대신 종목별 시행일을 쓴다.
	private static final List<Period> ANNOUNCED = List.of(
			new Period("2027년 정기 기사 1회", 1, LocalDate.parse("2027-02-12"), LocalDate.parse("2027-03-02")),
			new Period("2027년 정기 기사 2회", 1, LocalDate.parse("2027-05-07"), LocalDate.parse("2027-05-26")),
			new Period("2027년 정기 기사 3회", 1, LocalDate.parse("2027-08-13"), LocalDate.parse("2027-09-01")),
			practical("2027년 정기 기사 1회", "2027-04-18"),
			practical("2027년 정기 기사 2회", "2027-07-10"),
			practical("2027년 정기 기사 3회", "2027-11-06"));

	private static Period practical(String round, String date) {
		LocalDate day = LocalDate.parse(date);
		return new Period(round, 2, day, day);
	}

	private Schedule cache = new Schedule(ANNOUNCED, true);
	private Instant expires = Instant.MIN;

	public synchronized Schedule get() {
		if (Instant.now().isBefore(expires)) return cache;
		var request = HttpRequest.newBuilder(SOURCE).timeout(Duration.ofSeconds(6)).build();
		try {
			var response = client.send(request, HttpResponse.BodyHandlers.ofString());
			var periods = parse(response.body());
			if (response.statusCode() == 200 && !periods.isEmpty()) {
				var combined = new ArrayList<>(ANNOUNCED);
				for (Period period : periods) {
					// 같은 회차의 필기 일정은 최신 표로 갱신하고 실기 공통 기간보다 필답일을 우선한다.
					if (period.stage() == 2 && period.start().getYear() == 2027
							&& !period.start().equals(period.end())) continue;
					combined.removeIf(p -> p.stage() == period.stage() && p.round().equals(period.round()));
					combined.add(period);
				}
				cache = new Schedule(List.copyOf(combined), false);
				expires = Instant.now().plus(Duration.ofHours(6));
				return cache;
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (IOException | java.time.DateTimeException ignored) {
			// 응답 오류 시 마지막 조회 결과와 함께 갱신 실패를 알린다.
		}
		expires = Instant.now().plusSeconds(60);
		cache = new Schedule(cache.periods(), true);
		return cache;
	}

	static List<Period> parse(String html) {
		var result = new ArrayList<Period>();
		var rows = ROW.matcher(html.replaceAll("(?s)<!--.*?-->", ""));
		while (rows.find()) {
			var cells = CELL.matcher(rows.group(1)).results()
					.map(m -> m.group(1).replaceAll("<[^>]+>", " ").strip()).toList();
			if (cells.size() != 7 || !cells.get(0).matches("\\d{4}년.*기사.*회")) continue;
			// 구분, 필기 접수, 필기 시험, 발표, 실기 접수, 실기 시험, 발표
			for (int stage = 1; stage <= 2; stage++) {
				var dates = DATE.matcher(cells.get(stage * 3 - 1)).results()
						.map(m -> LocalDate.parse(m.group().replace('.', '-'))).toList();
				if (!dates.isEmpty()) result.add(new Period(cells.get(0), stage, dates.getFirst(), dates.getLast()));
			}
		}
		return List.copyOf(result);
	}
}
