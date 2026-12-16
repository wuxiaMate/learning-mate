# QuestCatalogTest.java · FC-QT-100-004

[원본](../../../backend/src/test/java/com/wuxiamate/quest/service/QuestCatalogTest.java) · [작업 기록](../README.md)

목표 47개 모두의 경계값을 검증한다. 종료일 기준 주간·일일 진행 지표 23개 계산에 사용한다.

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
// … 기존 구현 생략
import tools.jackson.databind.json.JsonMapper;
// … 기존 구현 생략
class QuestCatalogTest {
// … 기존 구현 생략
	void rejectsDuplicatesAndShortPools() {
		var quest = v1.daily().quests().getFirst();
		assertThatIllegalArgumentException().isThrownBy(() -> new QuestCatalog(List.of(v1, v1)));
// … 기존 구현 생략
			assertThatIllegalArgumentException().isThrownBy(() ->
					new QuestCatalog(List.of(new Version("v1", LocalDate.EPOCH, pool, v1.weekly()))));
		}
	}
// 수정 · 목표 47개 모두의 경계값을 검증한다

	@Test
	void checksAllThresholds() {
		var all = new java.util.ArrayList<>(v1.daily().quests());
		all.addAll(v1.weekly().quests());
		assertThat(all).hasSize(47);
		assertThat(all.stream().map(Quest::metric).distinct()).hasSize(23);
		for (var quest : all) {
			assertThat(quest.completed(quest.goal() - 1)).isFalse();
			assertThat(quest.completed(quest.goal())).isTrue();
			assertThat(quest.completed(quest.goal() + 1)).isTrue();
		}
	}
}
```
