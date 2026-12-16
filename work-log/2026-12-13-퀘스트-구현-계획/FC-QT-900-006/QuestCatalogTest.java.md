# QuestCatalogTest.java · FC-QT-900-006

[원본](../../../backend/src/test/java/com/wuxiamate/quest/service/QuestCatalogTest.java) · [작업 기록](../README.md)

첫 주 제한과 버전 전환·중복 코드 실패를 검증한다. 서버에서 기간별 목록 검증과 회원별 고정 추첨에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 첫 주 제한과 버전 전환·중복 코드 실패를 검증한다
package com.wuxiamate.quest.service;

import static org.assertj.core.api.Assertions.*;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import com.wuxiamate.quest.enums.QuestPeriod;
import com.wuxiamate.quest.service.QuestCatalog.*;

import tools.jackson.databind.json.JsonMapper;

class QuestCatalogTest {
	private final UUID user = UUID.fromString("00000000-0000-0000-0000-000000000001");
	private final LocalDate monday = LocalDate.parse("2026-12-07");
	final Version v1;

	QuestCatalogTest() throws IOException {
		v1 = JsonMapper.builder().build().readValue(
				new ClassPathResource("quest/catalog-v1.json").getContentAsByteArray(), Version.class);
	}

	@Test
	void drawsOncePerMemberAndPeriod() {
		var catalog = new QuestCatalog(List.of(v1));
		for (int day : new int[]{0, 3, 6}) {
			var joined = monday.plusDays(day);
			var draw = catalog.draw(user, QuestPeriod.WEEKLY, monday, joined);
			assertThat(draw.candidateCount()).isEqualTo(day == 0 ? 40 : day == 3 ? 36 : 32);
			assertThat(draw.quests()).hasSize(15).doesNotHaveDuplicates();
			assertThat(new QuestCatalog(List.of(v1)).draw(user, QuestPeriod.WEEKLY, monday, joined)).isEqualTo(draw);
		}
		var daily = catalog.draw(user, QuestPeriod.DAILY, monday, monday);
		assertThat(daily.quests()).hasSize(4).doesNotHaveDuplicates();
		assertThat(daily.candidateCount()).isEqualTo(7);
		assertThat(catalog.draw(new UUID(0, 2), QuestPeriod.DAILY, monday, monday)).isNotEqualTo(daily);
	}

	@Test
	void usesEffectiveDateOnlyAtPeriodStart() {
		var next = new Version("v2", monday.plusDays(2), v1.daily(), v1.weekly());
		var catalog = new QuestCatalog(List.of(next, v1));
		assertThat(catalog.draw(user, QuestPeriod.DAILY, monday.plusDays(1), monday).version()).isEqualTo("v1");
		assertThat(catalog.draw(user, QuestPeriod.DAILY, monday.plusDays(2), monday).version()).isEqualTo("v2");
		assertThat(catalog.draw(user, QuestPeriod.WEEKLY, monday, monday).version()).isEqualTo("v1");
		assertThat(catalog.draw(user, QuestPeriod.WEEKLY, monday.plusWeeks(1), monday).version()).isEqualTo("v2");
	}

	@Test
	void rejectsDuplicatesAndShortPools() {
		var quest = v1.daily().quests().getFirst();
		assertThatIllegalArgumentException().isThrownBy(() -> new QuestCatalog(List.of(v1, v1)));
		for (Pool pool : List.of(new Pool(1, List.of(quest, quest)), new Pool(2, List.of(quest)))) {
			assertThatIllegalArgumentException().isThrownBy(() ->
					new QuestCatalog(List.of(new Version("v1", LocalDate.EPOCH, pool, v1.weekly()))));
		}
	}
}
```
