package com.wuxiamate.focus.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.calculator.SessionTimeCalculator.Result;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;

@Mapper
public interface FocusSessionDao {

	record AutoEndCandidate(UUID id, UUID userId) {
	}

	List<AutoEndCandidate> findAutoEndCandidates(@Param("cutoff") Instant cutoff,
			@Param("afterId") UUID afterId, @Param("limit") int limit);

	record RecalculationTarget(UUID id, UUID userId) {
	}

	/** 1. 계산 버전이 현재와 다른 종료 수련을 수련 ID 순으로 조회 */
	List<RecalculationTarget> findOutdatedCalculations(@Param("calcVersion") int calcVersion,
			@Param("afterId") UUID afterId, @Param("limit") int limit);

	Optional<FocusSession> findOwnedForUpdate(@Param("userId") UUID userId, @Param("sessionId") UUID sessionId);

	void updateEventState(@Param("sessionId") UUID sessionId, @Param("state") SessionState state,
			@Param("stateChangedAt") Instant stateChangedAt, @Param("lastSeenAt") Instant lastSeenAt);

	void markEnded(@Param("sessionId") UUID sessionId, @Param("status") SessionStatus status,
			@Param("endedAt") Instant endedAt, @Param("endReason") String endReason,
			@Param("pushedPlanCount") int pushedPlanCount, @Param("updatedAt") Instant updatedAt);

	void updateCalculation(@Param("sessionId") UUID sessionId, @Param("result") Result result,
			@Param("calcVersion") int calcVersion, @Param("calculatedAt") Instant calculatedAt);

	Optional<FocusSession> findById(@Param("sessionId") UUID sessionId);

	/** 1. 사용자 소유 수련을 잠금 조회하고 종료 계산 결과를 함께 반환 */
	Optional<FocusSession> findByUserIdAndIdForUpdate(@Param("userId") UUID userId, @Param("sessionId") UUID sessionId);

	Optional<FocusSession> findByUserIdAndClientKey(@Param("userId") UUID userId, @Param("clientKey") UUID clientKey);

	Optional<FocusSession> findActive(@Param("userId") UUID userId);

	Optional<FocusSession> findAutoEnded(@Param("userId") UUID userId, @Param("sessionId") UUID sessionId);

	boolean existsByUserIdAndStatus(@Param("userId") UUID userId, @Param("status") SessionStatus status);

	int findLatestRoundNo(@Param("userId") UUID userId);

	int insert(FocusSession session);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
