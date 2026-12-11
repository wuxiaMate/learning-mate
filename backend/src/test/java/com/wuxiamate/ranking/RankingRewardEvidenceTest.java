package com.wuxiamate.ranking;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.wuxiamate.growth.service.SessionRewardService;
import com.wuxiamate.support.FocusDataApiTestSupport;

/** 수련 내공 지급에서 원본 이벤트까지 추적하는 SQL 검증 */
class RankingRewardEvidenceTest extends FocusDataApiTestSupport {
	@Autowired
	private SessionRewardService sessionRewardService;

	/**
	 * 1. 동일 시각에 순번이 다른 수련 이벤트를 넣고 종료 수련의 보상 정산
	 * 2. 원장 식별자로 확인 SQL을 실행해 시각·순번 순서와 이벤트 출처·내용 확인
	 * 3. 존재하지 않는 원장 식별자는 빈 결과인지 검증
	 */
	@Test
	void tracesACreditedRewardToItsEventsInTimelineOrder() throws Exception {
		Instant start = Instant.parse("2026-12-11T02:00:00Z");
		testClock.set(start.plusSeconds(3600));
		var member = user();
		var id = session(member, 1, "ENDED", start, start.plusSeconds(3600));
		jdbcTemplate.update("""
				INSERT INTO session_events (id, session_id, event_id, seq, type, source, occurred_at, payload)
				VALUES (?, ?, ?, 2, 'FOCUS', 'AI', ?, JSON_OBJECT('confidence', 0.98)),
				       (?, ?, ?, 1, 'START', 'USER', ?, NULL)
				""", UUID.randomUUID().toString(), id.toString(), UUID.randomUUID().toString(), utc(start),
				UUID.randomUUID().toString(), id.toString(), UUID.randomUUID().toString(), utc(start));
		sessionRewardService.settle(member.getId(), id);
		String ledgerId = jdbcTemplate.queryForObject("SELECT id FROM inner_power_ledger WHERE user_id = ?",
				String.class, member.getId().toString());

		String sql = Files.readString(Path.of("..", "docs", "backend", "sql", "ranking_reward_evidence.sql"));
		var evidence = jdbcTemplate.queryForList(sql, ledgerId);
		assertThat(evidence).extracting(row -> row.get("source")).containsExactly("USER", "AI");
		assertThat(evidence.getLast().get("payload").toString()).contains("confidence", "0.98");
		assertThat(evidence.getLast().get("session_id")).isEqualTo(id.toString());
		assertThat(evidence.getLast().get("amount")).isEqualTo(60);
		assertThat(jdbcTemplate.queryForList(sql, UUID.randomUUID().toString())).isEmpty();
	}
}
