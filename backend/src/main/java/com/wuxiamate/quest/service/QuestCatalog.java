package com.wuxiamate.quest.service;

import java.io.IOException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

import com.wuxiamate.quest.enums.QuestMetric;
import com.wuxiamate.quest.enums.QuestPeriod;

import tools.jackson.databind.json.JsonMapper;

/** 버전별 퀘스트 목록 검증과 회원별 고정 추첨 */
@Component
public class QuestCatalog {
	/** 과제의 고유 코드와 판정 지표·목표·고정 보상 */
	public record Quest(String id, String title, QuestMetric metric, int goal, int reward) {
		/** 1. 실제 집계가 목표 이상인지 판정 */
		public boolean completed(int value) {
			return value >= goal;
		}
	}

	/** 기간별 후보와 추첨 개수 */
	public record Pool(int drawCount, List<Quest> quests) {}

	/** 적용 시작일과 버전별 일일·주간 목록 */
	public record Version(String version, LocalDate effectiveFrom, Pool daily, Pool weekly) {}

	/** 적용 버전과 가입일 제한 후의 후보 수 및 선정 결과 */
	public record Draw(String version, int candidateCount, List<Quest> quests) {}

	private final TreeMap<LocalDate, Version> versions = new TreeMap<>();

	// ------------------------------------------------------------
	// 1. 목록 초기화와 검증
	// ------------------------------------------------------------

	/** 1. 클래스패스 리소스를 읽어 버전별 초기화에 전달, 읽기 실패 시 IOException 전파 */
	@Autowired
	public QuestCatalog(ResourcePatternResolver resolver, JsonMapper mapper) throws IOException {
		this(readVersions(resolver, mapper));
	}

	/**
	 * 1. 클래스패스의 버전별 JSON을 읽어 목록으로 변환
	 * 2. 리소스 접근 또는 지원하지 않는 지표의 역직렬화 실패 시 초기화 중단
	 */
	private static List<Version> readVersions(ResourcePatternResolver resolver, JsonMapper mapper) throws IOException {
		var result = new ArrayList<Version>();
		for (var file : resolver.getResources("classpath*:quest/catalog-*.json")) {
			result.add(mapper.readValue(file.getContentAsByteArray(), Version.class));
		}
		return result;
	}

	/**
	 * 1. 버전별 목록을 적용일 순으로 구성
	 * 2. 중복 버전·적용일 또는 기본 목록 부재 시 IllegalArgumentException으로 초기화 중단
	 */
	QuestCatalog(List<Version> catalogs) {
		var names = new HashSet<String>();
		for (Version version : catalogs) {
			Assert.hasText(version.version(), "목록 버전 누락");
			Assert.isTrue(version.version().length() <= 30 && names.add(version.version()), "목록 버전 오류");
			Assert.isTrue(versions.put(version.effectiveFrom(), version) == null, "목록 적용일 중복");
			validate(version.daily(), true);
			validate(version.weekly(), false);
		}
		Assert.isTrue(versions.floorKey(LocalDate.EPOCH) != null, "기본 목록 누락");
	}

	/**
	 * 1. 기간별 코드 접두어·길이·중복과 제목 및 목표·보상 양수 확인
	 * 2. 지표의 기간과 일요일 최소 후보 수 검사, 잘못된 목록은 IllegalArgumentException
	 */
	private void validate(Pool pool, boolean daily) {
		var ids = new HashSet<String>();
		for (var quest : pool.quests()) {
			Assert.isTrue(quest.id().matches((daily ? "d-" : "w-") + "[a-z0-9-]{1,28}")
					&& ids.add(quest.id()), "퀘스트 코드 오류");
			Assert.hasText(quest.title(), "퀘스트 제목 누락");
			Assert.isTrue(quest.goal() > 0 && quest.reward() > 0, "목표·보상 오류");
			Assert.isTrue(quest.metric() != null && quest.metric().name().startsWith("today") == daily, "지표 오류");
		}
		Assert.isTrue(pool.drawCount() > 0 && eligible(pool, 1).size() >= pool.drawCount(), "후보 부족");
	}

	/** 1. 버전과 코드가 일치하는 퀘스트 이름 반환, 목록에서 빠진 코드는 '퀘스트'로 표시 */
	public String title(String version, String code) {
		return versions.values().stream().filter(catalog -> catalog.version().equals(version))
				.flatMap(catalog -> Stream.concat(catalog.daily().quests().stream(), catalog.weekly().quests().stream()))
				.filter(quest -> quest.id().equals(code)).map(Quest::title).findFirst().orElse("퀘스트");
	}

	/** 1. 가입 첫 주에 달성할 수 없는 일수 지표만 제외하고 나머지 순서 유지 */
	private List<Quest> eligible(Pool pool, int days) {
		return pool.quests().stream().filter(q -> q.metric().eligible(days, q.goal())).toList();
	}

	// ------------------------------------------------------------
	// 2. 기간별 추첨
	// ------------------------------------------------------------

	/**
	 * 1. 기간 시작일에 유효한 최신 버전 선택, 주중 개정은 다음 주간 시작일부터 적용
	 * 2. 가입일부터 해당 일요일까지 남은 일수로 후보 제한
	 * 3. 회원·기간 유형·시작일의 고정 시드로 섞고 지정한 개수만 중복 없이 반환
	 */
	public Draw draw(UUID userId, QuestPeriod period, LocalDate start, LocalDate joined) {
		Version version = versions.floorEntry(start).getValue();
		Pool pool = period == QuestPeriod.DAILY ? version.daily() : version.weekly();
		int days = (int) Math.min(7, ChronoUnit.DAYS.between(joined, start.plusWeeks(1)));
		var candidates = new ArrayList<>(eligible(pool, days));
		long seed = userId.getMostSignificantBits() ^ userId.getLeastSignificantBits()
				^ start.toEpochDay() ^ period.name().hashCode();
		Collections.shuffle(candidates, new Random(seed));
		return new Draw(version.version(), candidates.size(), List.copyOf(candidates.subList(0, pool.drawCount())));
	}
}
