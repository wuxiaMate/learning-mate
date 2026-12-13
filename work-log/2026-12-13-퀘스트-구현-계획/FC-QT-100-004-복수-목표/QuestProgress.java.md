# QuestProgress.java · FC-QT-100-004-복수-목표

[원본](../../../backend/src/main/java/com/wuxiamate/quest/service/QuestProgress.java) · [작업 기록](../README.md)

종료일과 시작 시각을 구분하고 목표 이력 적용 순서를 설명한다. 한 회차로 순공 30분·90분 동시 달성과 개별 지급 검증에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.service;
// … 기존 구현 생략
import static com.wuxiamate.quest.enums.QuestMetric.*;
// … 기존 구현 생략
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
// … 기존 구현 생략
import org.springframework.stereotype.Service;
// … 기존 구현 생략
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.quest.dao.QuestDao;
import com.wuxiamate.quest.enums.QuestMetric;
import com.wuxiamate.user.dto.UserDailyGoal;
import com.wuxiamate.user.service.DailyGoalService;
// … 기존 구현 생략
import lombok.RequiredArgsConstructor;
// … 기존 구현 생략
public class QuestProgress {
	private final QuestDao questDao;
	private final AppTime appTime;
	private final DailyGoalService dailyGoalService;

// 수정 · 종료일과 시작 시각을 구분하고 목표 이력 적용 순서를 설명한다
	// ------------------------------------------------------------
	// 1. 수련·참여와 목표 달성 집계
	// ------------------------------------------------------------

	/**
	 * 1. 한국 월요일부터 오늘까지 끝난 인정 회차를 한 번에 조회
	 * 2. 시작 시각으로 아침·밤 분류 후 종료일에 종류·장소·장시간·시험·메모 반영
	 * 3. 과목과 날짜는 중복 제거, 순공은 초 단위 합산 후 분으로 절사
	 * 4. 방 참여는 별도 조회, 날짜별 목표 이력이 없으면 오늘에만 기본값 적용
	 */
	public Map<QuestMetric, Integer> calculate(UUID userId, Instant now) {
		LocalDate today = appTime.dateAt(now);
		Instant from = appTime.dayRange(appTime.weekStartAt(now)).from();
		Instant to = appTime.dayRange(today).to();
		var values = new EnumMap<QuestMetric, Integer>(QuestMetric.class);
```
