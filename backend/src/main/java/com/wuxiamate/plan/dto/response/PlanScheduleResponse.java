package com.wuxiamate.plan.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** 날짜 범위의 계획과 계획 없이 완료한 수련 */
public record PlanScheduleResponse(List<Entry> plans, List<UnplannedSession> unplannedSessions) {

	/** 계획 편집 정보와 서버에 확정된 순공·현재 상태 */
	public record Entry(PlanResponse plan, long actualFocusSeconds, boolean active, boolean pushed, boolean canDelete) {
	}

	/** 일정표의 별도 수련 블록과 삭제된 연결 계획 이름 */
	public record UnplannedSession(
			UUID id, String title, Instant startedAt, Instant endedAt, int focusSeconds, String deletedPlanTitle) {
	}
}
