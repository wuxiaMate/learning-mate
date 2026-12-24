package com.wuxiamate.ranking.dao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.ranking.RankingPeriod;

/** 랭킹 원천 집계와 발행 스냅숏 저장·조회 매퍼 */
@Mapper
public interface RankingDao {
	// ------------------------------------------------------------
	// 1. 매시 스냅숏 생성과 저장
	// ------------------------------------------------------------

	/** 1. 활성 상태인 화산파 일반 회원 수를 집계해 상위 비율의 분모로 사용 */
	int countEligibleMembers();

	/** 1. 시각별 집계 메타데이터를 저장하고 동일 시간 슬롯은 기본 키로 중복 차단 */
	void insertRun(Run run);

	/**
	 * 1. 활성 화산파 일반 회원의 누적 내공과 해당 주에 귀속된 원장 합계에서 양수 점수 집계
	 * 2. 종료 세션의 집중 구간 중 주간 경계와 겹치는 순공 초 합산
	 * 3. 점수만으로 공동 순위 부여, 같은 점수는 사용자 식별자로 표시 위치 결정
	 */
	List<Candidate> rankMembers(@Param("weekFrom") Instant weekFrom, @Param("capturedAt") Instant capturedAt);

	/** 1. 누적·주간 집계 행의 점수, 순위, 표시 위치와 주간 순공을 같은 시간 슬롯에 저장 */
	void insertRows(@Param("hourSlot") Instant hourSlot, @Param("rows") List<Candidate> rows);

	// ------------------------------------------------------------
	// 2. 순위표 조회 및 만료 정리
	// ------------------------------------------------------------

	/** 1. 주간 조회는 지정한 주, 누적 조회는 전체에서 최근 집계 두 건 반환 */
	List<Run> recentRuns(@Param("weekStart") LocalDate weekStart);

	/**
	 * 1. 지정한 집계의 상위 10행과 내 표시 위치 앞뒤 2행을 같은 목록으로 조회
	 * 2. 현재 랭킹 자격과 무호를 확인하고, 직전 집계가 있으면 비교 순위 연결
	 * 3. 인물 외형은 집계 시점이 아닌 현재 값을 사용해 변경 즉시 반영
	 */
	List<Standing> findVisibleStandings(@Param("hourSlot") Instant hourSlot, @Param("previousSlot") Instant previousSlot,
			@Param("period") RankingPeriod period, @Param("viewer") UUID viewer);

	/** 1. 집계 시각이 기준보다 이른 스냅숏을 삭제하고 삭제된 집계 수 반환 */
	int deleteOlderThan(@Param("threshold") Instant threshold);

	// ------------------------------------------------------------
	// 3. 합동 수련방 순위표 조회
	// ------------------------------------------------------------

	/** 1. 방에 남아 있는 멤버 중 현재 랭킹 자격이 있는 문하생 수 집계 */
	int countRoomMembers(@Param("roomId") UUID roomId);

	/**
	 * 1. 지정한 집계에서 방에 남아 있는 랭킹 자격 멤버의 행만 추출
	 * 2. 방 멤버끼리 점수로 공동 순위와 표시 위치를 다시 계산
	 * 3. 직전 집계도 같은 멤버 범위에서 순위를 다시 계산해 비교 순위 연결
	 * 4. 무호 대신 방 닉네임 반환, 인물 외형은 현재 값 사용
	 */
	List<Standing> findRoomStandings(@Param("hourSlot") Instant hourSlot, @Param("previousSlot") Instant previousSlot,
			@Param("period") RankingPeriod period, @Param("roomId") UUID roomId);

	/** 중복 확인용 배치 시간 슬롯과 실제 집계 시각·주 시작일·문하생 수 */
	record Run(Instant hourSlot, Instant capturedAt, LocalDate weekStart, int memberCount) {
	}

	/** 순위를 계산해 저장할 문하생별 집계 행 */
	record Candidate(RankingPeriod period, UUID userId, int position, int rank, long score,
			long totalInnerPower, Realm realm, long weekFocusSeconds) {
	}

	/** 화면 조회에 필요한 현재 순위, 직전 순위와 문하생 정보 */
	record Standing(UUID userId, int position, int rank, Integer previousRank, String nickname,
			long score, long totalInnerPower, Realm realm, Realm appearance, long weekFocusSeconds) {
	}
}
