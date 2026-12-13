package com.wuxiamate.quest.dao;

import java.time.Instant;
import java.time.LocalDate;
import com.wuxiamate.quest.enums.QuestPeriod;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface QuestDao {
	record Session(Instant startedAt, Instant endedAt, int seconds, String kind, String place,
			UUID subjectId, boolean exam, boolean note) {}

	List<Session> sessions(UUID userId, Instant from, Instant to);
	List<String> claimed(UUID userId, QuestPeriod period, LocalDate start);
	int entries(UUID userId, Instant from, Instant to);
}
