# QuestCatalog.java · FC-QT-900-006

[원본](../../../backend/src/main/java/com/wuxiamate/quest/service/QuestCatalog.java) · [작업 기록](../README.md)

버전과 후보를 검증하고 기간 시작일별로 동일한 순서를 재현한다. 서버에서 기간별 목록 검증과 회원별 고정 추첨에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 버전과 후보를 검증하고 기간 시작일별로 동일한 순서를 재현한다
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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

import com.wuxiamate.quest.enums.QuestMetric;
import com.wuxiamate.quest.enums.QuestPeriod;

import tools.jackson.databind.json.JsonMapper;

@Component
public class QuestCatalog {
	public record Quest(String id, String title, QuestMetric metric, int goal, int reward) {
		public boolean completed(int value) {
			return value >= goal;
		}
	}

	public record Pool(int drawCount, List<Quest> quests) {}
	public record Version(String version, LocalDate effectiveFrom, Pool daily, Pool weekly) {}
	public record Draw(String version, int candidateCount, List<Quest> quests) {}

	private final TreeMap<LocalDate, Version> versions = new TreeMap<>();

	@Autowired
	public QuestCatalog(ResourcePatternResolver resolver, JsonMapper mapper) throws IOException {
		this(readVersions(resolver, mapper));
	}

	private static List<Version> readVersions(ResourcePatternResolver resolver, JsonMapper mapper) throws IOException {
		var result = new ArrayList<Version>();
		for (var file : resolver.getResources("classpath*:quest/catalog-*.json")) {
			result.add(mapper.readValue(file.getContentAsByteArray(), Version.class));
		}
		return result;
	}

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

	private List<Quest> eligible(Pool pool, int days) {
		return pool.quests().stream().filter(q -> q.metric().eligible(days, q.goal())).toList();
	}

	// 적용일은 새 일일 목록의 첫날이다. 주간 목록은 그 날짜 이후 첫 월요일부터 쓴다.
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
```
