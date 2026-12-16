# QuestCatalogTest.java · 선언부-주석

[원본](../../../backend/src/test/java/com/wuxiamate/quest/service/QuestCatalogTest.java) · [작업 기록](../README.md)

목록 검증 및 추첨 재현성 테스트 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.service;
// … 기존 구현 생략
import static org.assertj.core.api.Assertions.*;
// … 기존 구현 생략
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
// … 기존 구현 생략
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
// … 기존 구현 생략
import com.wuxiamate.quest.enums.QuestPeriod;
import com.wuxiamate.quest.service.QuestCatalog.*;

import tools.jackson.databind.json.JsonMapper;

// 수정 · 목록 검증 및 추첨 재현성 테스트 역할을 선언에 명시했다
/** 목록 검증 및 추첨 재현성 테스트 */
class QuestCatalogTest {
	private final UUID user = UUID.fromString("00000000-0000-0000-0000-000000000001");
	private final LocalDate monday = LocalDate.parse("2026-12-07");
	final Version v1;

	/** 1. 테스트 대상의 기본 버전 리소스 읽기 */
	QuestCatalogTest() throws IOException {
		v1 = JsonMapper.builder().build().readValue(
				new ClassPathResource("quest/catalog-v1.json").getContentAsByteArray(), Version.class);
	}

	// ------------------------------------------------------------
	// 1. 버전과 목표 판정
	// ------------------------------------------------------------

	/** 1. 가입 요일별 후보 수와 재시작 후 고정 추첨 결과 대조 */
	@Test
	void drawsOncePerMemberAndPeriod() {
		var catalog = new QuestCatalog(List.of(v1));
		for (int day : new int[]{0, 3, 6}) {
			var joined = monday.plusDays(day);
// … 기존 구현 생략
		assertThat(daily.candidateCount()).isEqualTo(7);
		assertThat(catalog.draw(new UUID(0, 2), QuestPeriod.DAILY, monday, monday)).isNotEqualTo(daily);
	}

	/** 1. 주중 목록 교체 시 일일과 주간 전환 시점 구분 */
	@Test
	void usesEffectiveDateOnlyAtPeriodStart() {
		var next = new Version("v2", monday.plusDays(2), v1.daily(), v1.weekly());
		var catalog = new QuestCatalog(List.of(next, v1));
		assertThat(catalog.draw(user, QuestPeriod.DAILY, monday.plusDays(1), monday).version()).isEqualTo("v1");
// … 기존 구현 생략
		assertThat(catalog.draw(user, QuestPeriod.WEEKLY, monday, monday).version()).isEqualTo("v1");
		assertThat(catalog.draw(user, QuestPeriod.WEEKLY, monday.plusWeeks(1), monday).version()).isEqualTo("v2");
	}

	/** 1. 중복 버전·코드와 추첨 후보 부족 시 초기화 실패 확인 */
	@Test
	void rejectsDuplicatesAndShortPools() {
		var quest = v1.daily().quests().getFirst();
		assertThatIllegalArgumentException().isThrownBy(() -> new QuestCatalog(List.of(v1, v1)));
		for (Pool pool : List.of(new Pool(1, List.of(quest, quest)), new Pool(2, List.of(quest)))) {
// … 기존 구현 생략
					new QuestCatalog(List.of(new Version("v1", LocalDate.EPOCH, pool, v1.weekly()))));
		}
	}

	/** 1. 전체 후보의 목표 직전·정확한 달성·초과 판정 확인 */
	@Test
	void checksAllThresholds() {
		var all = new java.util.ArrayList<>(v1.daily().quests());
		all.addAll(v1.weekly().quests());
		assertThat(all).hasSize(47);
```
