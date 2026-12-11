package com.wuxiamate.focus.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.dao.TrainingRecordDao;
import com.wuxiamate.focus.dto.response.TrainingRecord;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TrainingRecordService {
	private final TrainingRecordDao dao;
	private final AppTime time;

	public TrainingRecord.Detail detail(UUID userId, UUID id) {
		return new TrainingRecord.Detail(ownedRecord(userId, id), dao.findSegments(id), dao.findEvents(id));
	}

	private TrainingRecord ownedRecord(UUID userId, UUID id) {
		TrainingRecord record = dao.findOne(userId, id);
		if (record == null) {
			throw new BusinessException(ErrorCode.SESSION_NOT_FOUND);
		}
		return record;
	}

	public List<TrainingRecord.Day> calendar(UUID userId, YearMonth month) {
		var from = time.dayRange(month.atDay(1)).from();
		var to = time.dayRange(month.plusMonths(1).atDay(1)).from();
		return dao.summarize(userId, from, to);
	}

	public List<TrainingRecord> onDate(UUID userId, LocalDate date) {
		var range = time.dayRange(date);
		return dao.findOnDate(userId, range.from(), range.to());
	}
}
