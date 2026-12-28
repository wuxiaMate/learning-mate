// 수련록 달력의 일정 계산. 달력의 한 주는 일요일에 시작한다.
import {
  WEEKDAYS,
  dateRange,
  localDate,
  monthBounds,
  shiftDate,
  timeMinutes,
  formatTime,
} from './dates'

export const EVENT_COLORS = {
  RED: { label: '빨강', accent: '#c0584a' },
  ORANGE: { label: '주황', accent: '#cf7f3e' },
  YELLOW: { label: '노랑', accent: '#c9a133' },
  GREEN: { label: '초록', accent: '#6f8f4e' },
  BLUE: { label: '파랑', accent: '#4f88a6' },
  NAVY: { label: '남색', accent: '#4b5d97' },
  PURPLE: { label: '보라', accent: '#8f5f92' },
  BLACK: { label: '검정', accent: '#5f574d' },
}

export const REPEAT_LABELS = { DAILY: '매일', WEEKLY: '매주', MONTHLY: '매월' }
export const CALENDAR_WEEKDAYS = ['일', ...WEEKDAYS.slice(0, 6)]

/** 1. 날짜가 속한 달을 일요일부터 토요일까지의 주 단위로 나누고 앞뒤 달의 날짜로 빈칸을 채움 */
export function monthWeeks(day) {
  const { from, to } = monthBounds(day)
  const first = shiftDate(from, -localDate(from).getDay())
  const last = shiftDate(to, 6 - localDate(to).getDay())
  const weeks = []
  for (let start = first; start <= last; start = shiftDate(start, 7)) {
    weeks.push(dateRange(start, 7))
  }
  return weeks
}

/** 1. 달력에 표시할 마지막 날 반환, 자정에 끝나는 시간 일정은 전날까지만 표시 */
export function lastDay({ allDay, startDate, endDate, endTime }) {
  if (allDay !== false || endDate === startDate || !endTime?.startsWith('00:00')) return endDate
  return shiftDate(endDate, -1)
}

/** 1. 그날 걸쳐 있는 일정만 반환 */
export function entriesOn(entries, day) {
  return entries.filter((entry) => entry.startDate <= day && lastDay(entry) >= day)
}

/** 1. 그날의 시작·종료 표시, 다른 날에서 이어지면 00:00, 다음 날로 이어지면 24:00 */
export function dayTimes(entry, day) {
  if (entry.allDay !== false) return ['종일']
  return [
    entry.startDate === day ? entry.startTime.slice(0, 5) : '00:00',
    entry.endDate === day ? entry.endTime.slice(0, 5) : '24:00',
  ]
}

/** 1. 날짜와 시각을 분 단위로 이동 (자정을 넘으면 날짜도 이동) */
export function shiftTime({ date, time }, minutes) {
  const total = timeMinutes(time) + minutes
  const days = Math.floor(total / 1440)
  return { date: shiftDate(date, days), time: formatTime(total - days * 1440) }
}

/** 1. 두 시점 사이의 분 (뒤가 빠르면 음수) */
export function minutesBetween(from, to) {
  const days = Math.round((Date.parse(to.date) - Date.parse(from.date)) / 86400000)
  return days * 1440 + timeMinutes(to.time) - timeMinutes(from.time)
}

/** 1. 반복 방식과 요일을 '매주 월·수' 형식으로 표시, 반복이 없으면 빈 문자열 */
export function repeatLabel(repeat) {
  if (!repeat) return ''
  const days = (repeat.weekdays ?? []).map((day) => WEEKDAYS[day - 1]).join('·')
  return [REPEAT_LABELS[repeat.type], days].filter(Boolean).join(' ')
}
