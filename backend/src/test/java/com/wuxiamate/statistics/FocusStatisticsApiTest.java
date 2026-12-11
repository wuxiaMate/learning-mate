package com.wuxiamate.statistics;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.wuxiamate.support.FocusDataApiTestSupport;
import com.wuxiamate.user.dao.UserDailyGoalDao;
import com.wuxiamate.user.dto.UserDailyGoal;

/** MySQL 확정 수련 기록을 이용한 순공 조회 API 통합 검증 */
class FocusStatisticsApiTest extends FocusDataApiTestSupport {
	private static final String STATS = "/api/stats/focus";
	private static final Instant NOW = Instant.parse("2026-12-11T03:00:00Z");

	@Autowired
	private UserDailyGoalDao userDailyGoalDao;

	/** 1. 모든 조회의 한국 날짜 및 목표 적용 기준을 같은 시각으로 고정 */
	@BeforeEach
	void fixTime() {
		testClock.set(NOW);
	}

	/**
	 * 1. 자정을 넘는 종료 수련에 집중·이탈·판정 불가·일시정지 구간과 목표 이력 준비
	 * 2. 비집중 구간, 진행·폐기 수련과 타 사용자 기록이 제외되는지 확인
	 * 3. 자정 전후 목표 달성률, 오늘과 일별 행 일치, 과목 삭제 후 집계 유지 검증
	 */
	@Test
	void splitsConfirmedFocusAcrossDaysAndUsesTheGoalEffectiveOnEachDate() throws Exception {
		var member = user();
		String auth = cookie(member);
		var otherMember = user();
		var from = Instant.parse("2026-12-10T14:30:00Z");
		var to = Instant.parse("2026-12-10T15:30:00Z");
		var completed = session(member, 1, "ENDED", from, to.plusSeconds(900));
		var subject = UUID.randomUUID().toString();
		jdbcTemplate.update("INSERT INTO subjects (id, user_id, name, color_key) VALUES (?, ?, '통계학', 'INK')",
				subject, member.getId().toString());
		jdbcTemplate.update("UPDATE focus_sessions SET subject_id = ? WHERE id = ?", subject, completed.toString());
		segment(completed, 1, "FOCUS", from, to);
		segment(completed, 2, "AWAY", to, to.plusSeconds(300));
		segment(completed, 3, "UNKNOWN", to.plusSeconds(300), to.plusSeconds(600));
		segment(completed, 4, "PAUSED", to.plusSeconds(600), to.plusSeconds(900));
		segment(session(member, 2, "ACTIVE", from, null), 1, "FOCUS", from, to);
		segment(session(member, 3, "DISCARDED", from, to), 1, "FOCUS", from, to);
		segment(session(otherMember, 1, "ENDED", from, to), 1, "FOCUS", from, to);
		userDailyGoalDao.insert(UserDailyGoal.forDay(member.getId(), LocalDate.parse("2026-12-10"), (short) 60, NOW));
		userDailyGoalDao.insert(UserDailyGoal.forDay(member.getId(), LocalDate.parse("2026-12-11"), (short) 120, NOW));

		var span = get(STATS + "?from=2026-12-09&to=2026-12-12", auth, 200).path("data");
		assertThat(span.path("totalFocusSeconds").asLong()).isEqualTo(3600);
		assertThat(span.path("days").size()).isEqualTo(4);
		assertThat(span.path("days").get(0).path("focusSeconds").asLong()).isZero();
		assertThat(span.path("days").get(0).path("goalSeconds").isNull()).isTrue();
		assertThat(span.path("days").get(1).path("achievementPercent").asInt()).isEqualTo(50);
		assertThat(span.path("days").get(2).path("achievementPercent").asInt()).isEqualTo(25);
		assertThat(span.path("days").get(3).path("goalSeconds").isNull()).isTrue();
		assertThat(get(STATS + "/today", auth, 200).path("data")).isEqualTo(span.path("days").get(2));
		var subjectResult = span.path("breakdown").path("subjects").get(0);
		assertThat(subjectResult.path("name").asString()).isEqualTo("통계학");
		assertThat(subjectResult.path("colorKey").asString()).isEqualTo("INK");
		assertThat(subjectResult.path("focusSeconds").asLong()).isEqualTo(3600);
		var detail = get(STATS + "?from=2026-12-10&to=2026-12-11&detailDate=2026-12-11", auth, 200)
				.path("data").path("breakdown");
		assertThat(detail.path("focusSeconds").asLong()).isEqualTo(1800);
		assertThat(detail.path("timeBuckets").get(0).path("focusSeconds").asLong()).isEqualTo(1800);
		jdbcTemplate.update("DELETE FROM subjects WHERE id = ?", subject);
		var deletedSubject = get(STATS + "?from=2026-12-10&to=2026-12-11", auth, 200)
				.path("data").path("breakdown").path("subjects").get(0);
		assertThat(deletedSubject.path("name").asString()).isEqualTo("과목 없음");
		assertThat(deletedSubject.path("focusSeconds").asLong()).isEqualTo(3600);
	}

	/**
	 * 1. 기록이 없는 오늘의 기본 목표와 미달성 응답 확인
	 * 2. 오전 6시를 넘는 집중 구간을 저장하고 인접 시간대에 각각 600초가 집계되는지 검증
	 */
	@Test
	void preservesAnEmptyDayAndSplitsAClockBucketAtSix() throws Exception {
		var member = user();
		String auth = cookie(member);
		var empty = get(STATS + "/today", auth, 200).path("data");
		assertThat(empty.path("goalSeconds").asLong()).isEqualTo(7200);
		assertThat(empty.path("goalAchieved").asBoolean()).isFalse();
		var from = Instant.parse("2026-12-10T20:50:00Z");
		var to = Instant.parse("2026-12-10T21:10:00Z");
		segment(session(member, 1, "ENDED", from, to), 1, "FOCUS", from, to);

		var buckets = get(STATS + "?from=2026-12-11&to=2026-12-11", auth, 200)
				.path("data").path("breakdown").path("timeBuckets");
		assertThat(buckets.get(0).path("focusSeconds").asLong()).isEqualTo(600);
		assertThat(buckets.get(1).path("focusSeconds").asLong()).isEqualTo(600);
	}

	/**
	 * 1. 비로그인 오늘 조회가 401을 반환하는지 확인
	 * 2. 존재하지 않는 날짜, 기간 역전, 범위 밖 상세 날짜에서 400 VALIDATION_FAILED 확인
	 */
	@Test
	void validatesDatesAndRequiresLogin() throws Exception {
		String auth = cookie(user());
		get(STATS + "/today", null, 401);
		for (String query : new String[] {"?from=2026-02-29&to=2026-03-01",
				"?from=2026-12-11&to=2026-12-10", "?from=2026-12-10&to=2026-12-11&detailDate=2026-12-09"}) {
			assertThat(get(STATS + query, auth, 400).path("error").path("code").asString())
					.isEqualTo("VALIDATION_FAILED");
		}
	}

	/**
	 * 1. 366일을 넘는 기간에 표시 월이 없으면 400 반환 확인
	 * 2. 표시 월을 지정하면 일별 행만 해당 월로 제한하고 전체 기간 합계와 상세가 유지되는지 검증
	 */
	@Test
	void boundsTheDailyPayloadButKeepsTheFullRangeTotal() throws Exception {
		var member = user();
		String auth = cookie(member);
		var from = Instant.parse("2026-12-09T02:00:00Z");
		var to = from.plusSeconds(1800);
		segment(session(member, 1, "ENDED", from, to), 1, "FOCUS", from, to);
		String range = STATS + "?from=2024-01-01&to=2026-12-11";
		get(range, auth, 400);
		var result = get(range + "&calendarMonth=2026-11-01", auth, 200).path("data");
		assertThat(result.path("calendarMonth").asString()).isEqualTo("2026-11-01");
		assertThat(result.path("totalFocusSeconds").asLong()).isEqualTo(1800);
		assertThat(result.path("breakdown").path("focusSeconds").asLong()).isEqualTo(1800);
		assertThat(result.path("days").size()).isEqualTo(30);
		assertThat(result.path("days").get(0).path("date").asString()).isEqualTo("2026-11-01");
	}
}
