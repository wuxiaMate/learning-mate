import {
  SERVICE_TIME_ZONE,
  clockFormatter,
  endMinutes,
  formatDuration,
  formatTime,
  timeMinutes,
  zonedDateKey,
} from './dates'

export const PLAN_COLORS = {
  RED: { label: '빨강', background: '#f1d9d2', accent: '#c0584a' },
  ORANGE: { label: '주황', background: '#f2dfcb', accent: '#cf7f3e' },
  YELLOW: { label: '노랑', background: '#f3e8c5', accent: '#c9a133' },
  GREEN: { label: '초록', background: '#e5e8d1', accent: '#6f8f4e' },
  BLUE: { label: '파랑', background: '#dce7ec', accent: '#4f88a6' },
  NAVY: { label: '남색', background: '#dce1ef', accent: '#4b5d97' },
  PURPLE: { label: '보라', background: '#ebddeb', accent: '#8f5f92' },
  BLACK: { label: '검정', background: '#e7e2da', accent: '#5f574d' },
}

const clock = clockFormatter(SERVICE_TIME_ZONE, true)
const START_OF_DAY = '00:00:00'

export function scheduleDate(value = Date.now()) {
  return zonedDateKey(new Date(value), SERVICE_TIME_ZONE)
}

export function scheduleClock(value) {
  return clock.format(new Date(value)).slice(0, 5)
}

// 시작과 종료 사이의 실제 칸을 선택한 한국 날짜에 맞춰 자릅니다.
export function slotOnDate(startsAt, endsAt, date) {
  const startDate = scheduleDate(startsAt)
  const endDate = scheduleDate(endsAt)
  if (date < startDate || date > endDate) return null

  const startClock = clock.format(new Date(startsAt))
  const endClock = clock.format(new Date(endsAt))
  if (date === endDate && endClock === START_OF_DAY) return null
  const start = date === startDate ? timeMinutes(startClock) : 0
  const end = date === endDate ? timeMinutes(endClock) + Number(endClock.slice(-2) !== '00') : 1440
  return start < end ? { start, end } : null
}

export function planFromResponse(plan) {
  return {
    ...plan,
    name: plan.title,
    date: scheduleDate(plan.startsAt),
    time: scheduleClock(plan.startsAt),
    end: scheduleClock(plan.endsAt),
    minutes: plan.targetMinutes,
    subject: plan.subjectName ?? '',
    exam: plan.examId ?? '',
  }
}

export function planMinutes(start, end) {
  const from = timeMinutes(start)
  const to = endMinutes(end)
  return to < from ? to + 1440 - from : to - from
}

export function splitScheduleTime(time) {
  const [hours, minute] = time.split(':')
  return {
    period: Number(hours) >= 12 ? 'pm' : 'am',
    hour: hours ? String(Number(hours) % 12 || 12).padStart(2, '0') : '',
    minute: minute ?? '',
  }
}

export function scheduleTimeValue({ period, hour, minute }) {
  if (!/^(0?[1-9]|1[0-2])$/.test(hour) || !/^[0-5]?[0-9]$/.test(minute)) return ''
  const hours = (Number(hour) % 12) + (period === 'pm' ? 12 : 0)
  return formatTime(hours * 60 + Number(minute))
}

export function planTimeLabel(startsAt, endsAt) {
  const nextDay = scheduleDate(startsAt) !== scheduleDate(endsAt) ? '다음 날 ' : ''
  return `${scheduleClock(startsAt)}–${nextDay}${scheduleClock(endsAt)}`
}

export function planFocusLabel(plan, localDuration) {
  return `${formatDuration(plan.actualFocusSeconds * 1000 + localDuration)} / ${plan.minutes}분`
}

export function nextFreeMinute(blocks, date, from, duration) {
  const slots = blocks
    .map(({ startsAt, endsAt }) => slotOnDate(startsAt, endsAt, date))
    .filter(Boolean)
    .sort((left, right) => left.start - right.start)
  for (const slot of slots) {
    if (from + duration <= slot.start) return from
    from = Math.max(from, slot.end)
  }
  return from + duration <= 1440 ? from : null
}
