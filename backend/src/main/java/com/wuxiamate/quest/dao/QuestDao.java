package com.wuxiamate.quest.dao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;

import com.wuxiamate.quest.enums.QuestPeriod;

@Mapper
public interface QuestDao {
	record Session(Instant startedAt, Instant endedAt, int seconds, String kind, String place,
			UUID subjectId, boolean exam, boolean note) {}

	List<Session> sessions(UUID userId, Instant from, Instant to);
	List<String> claimed(UUID userId, QuestPeriod period, LocalDate start);
	record Receipt(String version, int reward, Instant claimedAt) {}

	Receipt receipt(UUID userId, QuestPeriod period, LocalDate start, String code);
	void insertClaim(UUID id, UUID userId, QuestPeriod period, LocalDate start, String code,
			String version, int goal, int value, int reward, Instant now);
	void insertLedger(UUID id, UUID userId, UUID claimId, int reward, Instant now);

	int entries(UUID userId, Instant from, Instant to);
}
