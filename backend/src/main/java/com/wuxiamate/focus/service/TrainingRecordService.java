package com.wuxiamate.focus.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.exam.dao.ExamDao;
import com.wuxiamate.focus.dao.TrainingRecordDao;
import com.wuxiamate.focus.dto.request.EditTrainingRecordRequest;
import com.wuxiamate.focus.dto.request.TrainingRecordSearch;
import com.wuxiamate.focus.dto.response.TrainingRecord;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.subject.dao.SubjectDao;
import com.wuxiamate.user.dao.UserDao;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TrainingRecordService {
	private final TrainingRecordDao dao;
	private final AppTime time;
	private final UserDao userDao;
	private final SubjectDao subjectDao;
	private final ExamDao examDao;

	@Transactional
	public TrainingRecord edit(UUID userId, UUID id, EditTrainingRecordRequest request) {
		userDao.findByIdForUpdate(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		TrainingRecord current = ownedRecord(userId, id);
		if (request.subjectId() != null && subjectDao.findByIdAndUserId(request.subjectId(), userId).isEmpty()) {
			throw new BusinessException(ErrorCode.SUBJECT_NOT_FOUND);
		}
		if (request.examId() != null && !request.examId().equals(current.examId())
				&& !examDao.existsVisible(request.examId(), userId)) {
			throw new BusinessException(ErrorCode.EXAM_NOT_FOUND);
		}
		dao.edit(userId, id, request, time.now());
		return ownedRecord(userId, id);
	}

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

	public TrainingRecord.Dates searchDates(UUID userId, TrainingRecordSearch criteria) {
		int firstMonth = criteria.month() == null ? 1 : criteria.month();
		LocalDate start = LocalDate.of(criteria.year(), firstMonth, 1);
		boolean entireYear = criteria.month() == null;
		LocalDate end = entireYear ? start.plusYears(1) : start.plusMonths(1);
		var from = time.dayRange(start).from();
		var to = time.dayRange(end).from();
		int size = entireYear ? 10 : start.lengthOfMonth();
		int page = entireYear && criteria.page() != null ? criteria.page() : 0;
		var days = dao.searchDates(userId, from, to, criteria, entireYear && criteria.oldestFirst(),
				size, page * size);
		long total = entireYear ? dao.countSearchDates(userId, from, to, criteria) : days.size();
		return new TrainingRecord.Dates(days, total, page, size);
	}

	public List<TrainingRecord> searchOnDate(UUID userId, LocalDate date, TrainingRecordSearch criteria) {
		if (date.getYear() != criteria.year()
				|| criteria.month() != null && date.getMonthValue() != criteria.month()) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		var range = time.dayRange(date);
		return dao.searchOnDate(userId, range.from(), range.to(), criteria);
	}

	public List<TrainingRecord> onDate(UUID userId, LocalDate date) {
		var range = time.dayRange(date);
		return dao.findOnDate(userId, range.from(), range.to());
	}
}
