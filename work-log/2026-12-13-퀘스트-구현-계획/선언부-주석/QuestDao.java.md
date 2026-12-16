# QuestDao.java · 선언부-주석

[원본](../../../backend/src/main/java/com/wuxiamate/quest/dao/QuestDao.java) · [작업 기록](../README.md)

회원별 수련·참여 집계와 퀘스트 지급 근거 저장 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.dao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;

import com.wuxiamate.quest.enums.QuestPeriod;

// 수정 · 회원별 수련·참여 집계와 퀘스트 지급 근거 저장 역할을 선언에 명시했다
/** 회원별 수련·참여 집계와 퀘스트 지급 근거 저장 */
@Mapper
public interface QuestDao {
	/** 퀘스트 인정 회차의 판정 정보, 시험과 메모는 유무만 전달 */
	record Session(Instant startedAt, Instant endedAt, int seconds, String kind, String place,
			UUID subjectId, boolean exam, boolean note) {}

	// ------------------------------------------------------------
	// 1. 수련과 수령 이력 조회
	// ------------------------------------------------------------

	/** 1. 기간 내 본인이 종료하고 순공 1,800초 이상인 회차만 조회 */
	List<Session> sessions(UUID userId, Instant from, Instant to);

	/** 1. 지정 기간과 회원의 참여 행 집계, 기존 참여 소켓 재연결은 추가 없음 */
	int entries(UUID userId, Instant from, Instant to);

	/** 1. 회원·기간 유형·시작일이 일치하는 수령 코드 조회 */
	List<String> claimed(UUID userId, QuestPeriod period, LocalDate start);

	/** 중복 수령 요청을 복구할 최초 지급 정보 */
	record Receipt(String version, int reward, Instant claimedAt) {}

	/** 1. 동일 과제의 이전 수령 확인, 미수령이면 빈 결과 반환 */
	Receipt receipt(UUID userId, QuestPeriod period, LocalDate start, String code);

	// ------------------------------------------------------------
	// 2. 수령 및 원장 기록
	// ------------------------------------------------------------

	/** 1. 과제 코드와 버전·목표·판정값·정액 및 수령 시각 기록 */
	void insertClaim(UUID id, UUID userId, QuestPeriod period, LocalDate start, String code,
			String version, int goal, int value, int reward, Instant now);

	/** 1. 수령 식별자를 연결해 같은 시각의 퀘스트 내공 원장 저장 */
	void insertLedger(UUID id, UUID userId, UUID claimId, int reward, Instant now);
}
```
