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

/**
 * 큐넷 정보처리기사의 회차별 필기·실기 접수·시험·합격 발표 일정
 * - ANNOUNCED: 큐넷 표에 아직 없는 2027년 일정 (공단 공고 제2026-195호)
 * - 실기는 기사 공통 실기 기간 대신 정보처리기사 필답형 시행일 사용
 * - 실기 합격 발표는 중앙채점 종목 기준인 2차 발표일 사용
 */
@Service
public class InformationExamSchedule {
	/** 한 회차의 필기(1) 또는 실기(2) 일정. start·end는 시험 기간, 접수·발표일은 없으면 null */
	public record Period(String round, int stage, LocalDate registerStart, LocalDate registerEnd,
			LocalDate start, LocalDate end, LocalDate passDate) {}

	public record Schedule(List<Period> periods, boolean unavailable) {}

	private static final URI SOURCE = URI.create("https://www.q-net.or.kr/crf005.do?id=crf00503s02&gSite=Q&gId=&jmCd=1320&jmInfoDivCcd=B0&seriesCd=3");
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

	private Schedule cache = new Schedule(ANNOUNCED, true);
	private Instant expires = Instant.MIN;

	/**
	 * 회차별 일정 조회
	 * 1. 유효한 캐시가 있으면 그대로 반환 (성공 6시간, 실패 1분)
	 * 2. 큐넷 표를 읽어 같은 회차·단계의 공고 일정을 최신 값으로 교체
	 * 3. 2027년 실기가 하루가 아닌 공통 기간이면 공고의 필답형 시행일 유지
	 * 4. 응답 오류면 마지막 일정을 unavailable=true로 반환
	 */
	public synchronized Schedule get() {
		if (Instant.now().isBefore(expires)) return cache;
		var request = HttpRequest.newBuilder(SOURCE).timeout(Duration.ofSeconds(6)).build();
		try {
			var response = client.send(request, HttpResponse.BodyHandlers.ofString());
			var periods = parse(response.body());
			if (response.statusCode() == 200 && !periods.isEmpty()) {
				var combined = new ArrayList<>(ANNOUNCED);
				for (Period period : periods) {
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
		}
		expires = Instant.now().plusSeconds(60);
		cache = new Schedule(cache.periods(), true);
		return cache;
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
