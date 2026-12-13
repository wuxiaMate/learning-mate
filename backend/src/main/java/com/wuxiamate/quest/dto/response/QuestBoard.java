package com.wuxiamate.quest.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.wuxiamate.quest.enums.QuestPeriod;

/** 같은 시각에 조회한 일일·주간 퀘스트 현황 */
public record QuestBoard(Instant serverTime, Page daily, Page weekly) {
	/** 기간의 만료 시각과 추첨 정보 및 선정된 과제 */
	public record Page(QuestPeriod periodType, LocalDate periodStart, Instant expiresAt, String catalogVersion,
			int candidateCount, int drawCount, int daysLeft, List<Item> quests) {}

	/** 진행 중·수령 가능·수령 완료 구분 */
	public enum Status { IN_PROGRESS, CLAIMABLE, CLAIMED }

	/** 화면 표시용 과제와 목표 이내의 진행량 */
	public record Item(String id, String title, String unit, int current, int goal, int reward, Status status) {}
}
