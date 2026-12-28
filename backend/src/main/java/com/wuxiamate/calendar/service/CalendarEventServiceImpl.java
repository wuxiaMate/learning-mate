package com.wuxiamate.calendar.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.calendar.dao.CalendarEventDao;
import com.wuxiamate.calendar.dao.CalendarEventSeriesDao;
import com.wuxiamate.calendar.dto.CalendarEvent;
import com.wuxiamate.calendar.dto.CalendarEventWrite;
import com.wuxiamate.calendar.dto.EventRepeat;
import com.wuxiamate.calendar.dto.request.EventSaveRequest;
import com.wuxiamate.calendar.dto.response.EventResponse;
import com.wuxiamate.calendar.enums.EventRepeatType;
import com.wuxiamate.calendar.enums.EventScope;
import com.wuxiamate.global.dto.VersionGuard;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.user.dao.UserDao;

import lombok.RequiredArgsConstructor;

/** 서로 겹칠 수 있는 일정과 날짜별로 펼쳐 저장한 반복 일정 관리 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CalendarEventServiceImpl implements CalendarEventService {

	private static final int MAX_DAYS = 365;

	private final CalendarEventDao calendarEventDao;
	private final CalendarEventSeriesDao calendarEventSeriesDao;
	private final UserDao userDao;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 일정 조회
	// ------------------------------------------------------------

	/**
	 * 날짜 범위의 일정 조회
	 * 1. 날짜 범위 검증 (잘못된 범위는 400 VALIDATION_FAILED)
	 * 2. 시작일 0시부터 종료일 다음 날 0시까지 겹치는 일정 반환
	 */
	@Override
	public List<EventResponse> list(UUID userId, LocalDate from, LocalDate to) {
		checkDate(from);
		checkDate(to);
		require(!to.isBefore(from));
		return calendarEventDao.findRange(userId, appTime.dayRange(from).from(), appTime.dayRange(to).to()).stream()
				.map(this::response)
				.toList();
	}

	/** 1. 저장 시각을 한국 날짜·시각으로 변환, 종일 일정은 시각을 비우고 마지막 날을 종료일로 표시 */
	private EventResponse response(CalendarEvent event) {
		LocalDate endDate = appTime.dateAt(event.endsAt());
		return new EventResponse(event.id(), event.title(), event.colorKey(), event.allDay(),
				appTime.dateAt(event.startsAt()), event.allDay() ? null : appTime.timeAt(event.startsAt()),
				event.allDay() ? endDate.minusDays(1) : endDate, event.allDay() ? null : appTime.timeAt(event.endsAt()),
				event.alarm(), event.repeat(), event.version());
	}

	// ------------------------------------------------------------
	// 2. 일정 추가
	// ------------------------------------------------------------

	/**
	 * 일정 추가
	 * 1. 사용자 잠금과 입력 검증 (오류 400 VALIDATION_FAILED)
	 * 2. 반복이 없으면 한 건 저장, 있으면 마지막 날짜까지 펼쳐 저장
	 * 3. 저장한 일정 반환, 반복이면 첫 일정 반환
	 */
	@Transactional
	@Override
	public EventResponse create(UUID userId, EventSaveRequest body) {
		lockUser(userId);
		checkInput(body);
		UUID id = UuidV7.next();
		if (body.repeat() == null) {
			calendarEventDao.insertAll(userId, List.of(write(id, null, body.startDate(), body)), appTime.now());
		} else {
			insertSeries(userId, id, body, List.of());
		}
		return get(userId, id);
	}

	/**
	 * 반복 일정 저장
	 * 1. 반복 규칙에 맞는 날짜 계산, 따로 고친 일정이 있는 날짜는 제외
	 * 2. 남은 날짜가 없으면 400 VALIDATION_FAILED
	 * 3. 규칙 저장 후 따로 고친 일정을 새 규칙으로 옮기고 날짜별 일정 저장, 첫 일정은 지정한 ID 사용
	 */
	private void insertSeries(UUID userId, UUID firstId, EventSaveRequest body, List<CalendarEvent> kept) {
		Set<LocalDate> keptDates = kept.stream().map(CalendarEvent::occurrenceDate).collect(Collectors.toSet());
		List<LocalDate> dates = repeatDates(body.startDate(), body.repeat()).stream()
				.filter(date -> !keptDates.contains(date))
				.toList();
		require(!dates.isEmpty());
		UUID seriesId = UuidV7.next();
		Instant now = appTime.now();
		List<Integer> weekdays = weekdays(body.repeat());
		calendarEventSeriesDao.insert(userId, seriesId, body.repeat().type(),
				weekdays.isEmpty() ? null : weekdays.toString(), body.repeat().endsOn(), now);
		if (!kept.isEmpty()) {
			calendarEventDao.moveToSeries(userId, kept.stream().map(CalendarEvent::id).toList(), seriesId);
		}
		List<CalendarEventWrite> events = new ArrayList<>();
		for (LocalDate date : dates) {
			events.add(write(events.isEmpty() ? firstId : UuidV7.next(), seriesId, date, body));
		}
		calendarEventDao.insertAll(userId, events, now);
	}

	/**
	 * 반복 날짜 계산
	 * 1. 매일: 시작일부터 마지막 날짜까지 모든 날
	 * 2. 매주: 그 기간에서 고른 요일
	 * 3. 매월: 시작일과 같은 날짜, 그 날짜가 없는 달은 제외
	 */
	private List<LocalDate> repeatDates(LocalDate start, EventRepeat repeat) {
		if (repeat.type() == EventRepeatType.MONTHLY) {
			return IntStream.rangeClosed(0, (int) ChronoUnit.MONTHS.between(start, repeat.endsOn()))
					.mapToObj(start::plusMonths)
					.filter(date -> date.getDayOfMonth() == start.getDayOfMonth())
					.toList();
		}
		List<Integer> weekdays = weekdays(repeat);
		Stream<LocalDate> days = start.datesUntil(repeat.endsOn().plusDays(1));
		return days.filter(date -> weekdays.isEmpty() || weekdays.contains(date.getDayOfWeek().getValue())).toList();
	}

	/** 1. 중복 없이 정렬한 반복 요일 반환, 없으면 빈 목록 */
	private List<Integer> weekdays(EventRepeat repeat) {
		return repeat.weekdays() == null ? List.of() : repeat.weekdays().stream().distinct().sorted().toList();
	}

	// ------------------------------------------------------------
	// 3. 일정 수정
	// ------------------------------------------------------------

	/**
	 * 일정 수정
	 * 1. 사용자 잠금, 소유권과 조회 버전 확인 (404 EVENT_NOT_FOUND, 409 CONCURRENT_MODIFICATION)
	 * 2. 입력 검증 (오류 400 VALIDATION_FAILED)
	 * 3. 범위에 따라 고른 일정만 또는 이후 반복까지 수정하고 고른 일정 반환
	 */
	@Transactional
	@Override
	public EventResponse update(UUID userId, UUID id, EventScope scope, EventSaveRequest body) {
		lockUser(userId);
		CalendarEvent current = find(userId, id);
		checkVersion(current, body.version());
		checkInput(body);
		if (scope == EventScope.FOLLOWING) {
			updateFollowing(userId, current, body);
		} else {
			updateOne(userId, current, body);
		}
		return get(userId, id);
	}

	/**
	 * 고른 일정만 수정
	 * 1. 반복에 속한 일정이면 규칙은 바꿀 수 없음 (규칙을 보내면 400 VALIDATION_FAILED), 따로 고친 일정으로 표시
	 * 2. 단일 일정에 반복을 추가하면 같은 ID를 첫 일정으로 하는 반복으로 교체
	 */
	private void updateOne(UUID userId, CalendarEvent current, EventSaveRequest body) {
		boolean recurring = current.seriesId() != null;
		require(!recurring || body.repeat() == null);
		if (body.repeat() != null) {
			calendarEventDao.deleteAll(userId, List.of(current.id()));
			insertSeries(userId, current.id(), body, List.of());
			return;
		}
		var event = write(current.id(), null, body.startDate(), body);
		if (recurring) event = attach(event, current.seriesId(), current.occurrenceDate());
		save(userId, event, recurring, current.version());
	}

	/**
	 * 고른 날부터 이후 반복 수정
	 * 1. 반복에 속하지 않은 일정이면 400 VALIDATION_FAILED
	 * 2. 반복을 없애면 이후 일정을 지우고 고른 일정만 단일 일정으로 유지
	 * 3. 날짜와 규칙이 그대로면 이후 일정의 내용만 교체, 따로 고친 일정은 유지
	 * 4. 날짜나 규칙이 바뀌면 이후 일정을 새 반복으로 교체, 새 기간 안의 따로 고친 일정은 유지
	 */
	private void updateFollowing(UUID userId, CalendarEvent current, EventSaveRequest body) {
		require(current.seriesId() != null);
		List<CalendarEvent> following =
				calendarEventDao.findFollowing(userId, current.seriesId(), current.occurrenceDate());
		if (body.repeat() == null) {
			save(userId, write(current.id(), null, body.startDate(), body), false, current.version());
			deleteAll(userId, following.stream().filter(event -> !event.id().equals(current.id())).toList());
			closeSeries(userId, current);
			return;
		}
		if (sameSchedule(current, body)) {
			for (CalendarEvent event : following) {
				if (event.detached() && !event.id().equals(current.id())) continue;
				save(userId, write(event.id(), current.seriesId(), event.occurrenceDate(), body), false, event.version());
			}
			return;
		}
		List<CalendarEvent> kept = following.stream()
				.filter(event -> event.detached() && !event.id().equals(current.id()))
				.filter(event -> !event.occurrenceDate().isBefore(body.startDate())
						&& !event.occurrenceDate().isAfter(body.repeat().endsOn()))
				.toList();
		deleteAll(userId, following.stream().filter(event -> !kept.contains(event)).toList());
		insertSeries(userId, current.id(), body, kept);
		closeSeries(userId, current);
	}

	/** 1. 시작 날짜와 반복 방식·요일·마지막 날짜가 모두 저장된 값과 같은지 확인 */
	private boolean sameSchedule(CalendarEvent current, EventSaveRequest body) {
		EventRepeat before = current.repeat();
		return body.startDate().equals(current.occurrenceDate())
				&& before.type() == body.repeat().type()
				&& weekdays(before).equals(weekdays(body.repeat()))
				&& before.endsOn().equals(body.repeat().endsOn());
	}

	// ------------------------------------------------------------
	// 4. 일정 삭제
	// ------------------------------------------------------------

	/**
	 * 일정 삭제
	 * 1. 사용자 잠금, 소유권과 조회 버전 확인 (404 EVENT_NOT_FOUND, 409 CONCURRENT_MODIFICATION)
	 * 2. 이후 모두이면 고른 날부터 같은 반복 삭제 (반복이 아니면 400 VALIDATION_FAILED), 아니면 한 건 삭제
	 * 3. 남은 일정이 없는 반복 규칙 정리
	 */
	@Transactional
	@Override
	public void delete(UUID userId, UUID id, EventScope scope, int version) {
		lockUser(userId);
		CalendarEvent current = find(userId, id);
		checkVersion(current, version);
		if (scope == EventScope.FOLLOWING) {
			require(current.seriesId() != null);
			deleteAll(userId, calendarEventDao.findFollowing(userId, current.seriesId(), current.occurrenceDate()));
			closeSeries(userId, current);
			return;
		}
		deleteAll(userId, List.of(current));
		if (current.seriesId() != null) calendarEventSeriesDao.deleteIfEmpty(userId, current.seriesId());
	}

	/** 1. 대상이 있을 때만 일정 삭제 */
	private void deleteAll(UUID userId, List<CalendarEvent> events) {
		if (!events.isEmpty()) calendarEventDao.deleteAll(userId, events.stream().map(CalendarEvent::id).toList());
	}

	/** 1. 앞부분만 남은 반복은 고른 날의 전날로 마감, 남은 일정이 없으면 규칙 삭제 */
	private void closeSeries(UUID userId, CalendarEvent current) {
		calendarEventSeriesDao.updateEndsOn(userId, current.seriesId(), current.occurrenceDate().minusDays(1), appTime.now());
		calendarEventSeriesDao.deleteIfEmpty(userId, current.seriesId());
	}

	// ------------------------------------------------------------
	// 5. 입력 검증과 저장 값 변환
	// ------------------------------------------------------------

	/**
	 * 입력 검증 (오류는 모두 400 VALIDATION_FAILED)
	 * 1. 날짜 범위와 최대 365일 길이 확인
	 * 2. 종일 일정은 시각과 알람이 없어야 함
	 * 3. 시간 일정은 분 단위 시각이 모두 있고 종료가 시작보다 늦어야 함
	 * 4. 반복은 시작일부터 365일 이내, 요일은 매주 반복에만 필요
	 */
	private void checkInput(EventSaveRequest body) {
		checkDate(body.startDate());
		checkDate(body.endDate());
		require(!body.endDate().isBefore(body.startDate())
				&& !body.endDate().isAfter(body.startDate().plusDays(MAX_DAYS)));
		if (body.allDay()) {
			require(body.startTime() == null && body.endTime() == null && !body.alarm());
		} else {
			require(isMinute(body.startTime()) && isMinute(body.endTime())
					&& body.endDate().atTime(body.endTime()).isAfter(body.startDate().atTime(body.startTime())));
		}
		EventRepeat repeat = body.repeat();
		if (repeat == null) return;
		require(!repeat.endsOn().isBefore(body.startDate())
				&& !repeat.endsOn().isAfter(body.startDate().plusDays(MAX_DAYS))
				&& (repeat.type() == EventRepeatType.WEEKLY) == !weekdays(repeat).isEmpty());
	}

	/** 1. 초 없이 분까지만 입력한 시각인지 확인 */
	private boolean isMinute(LocalTime time) {
		return time != null && time.equals(time.truncatedTo(ChronoUnit.MINUTES));
	}

	/**
	 * 날짜별 저장 값 생성
	 * 1. 입력한 시작일과 종료일의 간격을 지정한 날짜에 적용
	 * 2. 종일 일정은 첫날 0시부터 마지막 날 다음 0시까지로 변환
	 * 3. 반복에 속하면 지정한 날짜를 원래 날짜로 기록
	 */
	private CalendarEventWrite write(UUID id, UUID seriesId, LocalDate date, EventSaveRequest body) {
		LocalDate endDate = date.plusDays(ChronoUnit.DAYS.between(body.startDate(), body.endDate()));
		Instant start = body.allDay() ? appTime.dayRange(date).from() : appTime.atTime(date, body.startTime());
		Instant end = body.allDay() ? appTime.dayRange(endDate).to() : appTime.atTime(endDate, body.endTime());
		return new CalendarEventWrite(id, seriesId, seriesId == null ? null : date, body.title(), body.colorKey(),
				body.allDay(), start, end, body.alarm());
	}

	/** 1. 옮긴 날짜와 상관없이 원래 반복과 원래 날짜 유지 */
	private CalendarEventWrite attach(CalendarEventWrite event, UUID seriesId, LocalDate occurrenceDate) {
		return new CalendarEventWrite(event.id(), seriesId, occurrenceDate, event.title(), event.colorKey(),
				event.allDay(), event.startsAt(), event.endsAt(), event.alarm());
	}

	/** 1. 조회 버전이 맞을 때만 저장 (먼저 바뀌었으면 409 CONCURRENT_MODIFICATION) */
	private void save(UUID userId, CalendarEventWrite event, boolean detached, int version) {
		if (calendarEventDao.update(userId, event, detached, version, appTime.now()) != 1) {
			throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
		}
	}

	/** 1. 사용자 행을 잠가 일정 쓰기와 계정 삭제를 직렬화 (없으면 404 USER_NOT_FOUND) */
	private void lockUser(UUID userId) {
		userDao.findByIdForUpdate(userId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}

	/** 1. 소유한 일정 조회 (없으면 404 EVENT_NOT_FOUND) */
	private CalendarEvent find(UUID userId, UUID id) {
		return calendarEventDao.findById(userId, id)
				.orElseThrow(() -> new BusinessException(ErrorCode.EVENT_NOT_FOUND));
	}

	/** 1. 저장 결과를 다시 조회해 응답으로 변환 */
	private EventResponse get(UUID userId, UUID id) {
		return response(find(userId, id));
	}

	/** 1. 버전 누락은 400 VALIDATION_FAILED, 오래된 버전은 409 CONCURRENT_MODIFICATION */
	private void checkVersion(CalendarEvent current, Integer version) {
		require(version != null);
		VersionGuard.check(current.version(), version);
	}

	/** 1. DB에 저장할 수 있는 연도인지 확인 (오류 400 VALIDATION_FAILED) */
	private void checkDate(LocalDate date) {
		require(date.getYear() >= 1900 && date.getYear() <= 9000);
	}

	/** 1. 조건이 맞지 않으면 400 VALIDATION_FAILED */
	private void require(boolean valid) {
		if (!valid) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
	}
}
