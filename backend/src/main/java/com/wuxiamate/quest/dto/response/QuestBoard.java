package com.wuxiamate.quest.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.wuxiamate.quest.enums.QuestPeriod;

public record QuestBoard(Instant serverTime, Page daily, Page weekly) {
	public record Page(QuestPeriod periodType, LocalDate periodStart, Instant expiresAt, String catalogVersion,
			int candidateCount, int drawCount, int daysLeft, List<Item> quests) {}

	public enum Status { IN_PROGRESS, CLAIMABLE, CLAIMED }

	public record Item(String id, String title, String unit, int current, int goal, int reward, Status status) {}
}
