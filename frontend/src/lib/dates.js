// 수련장에서 쓰는 날짜·시간 계산이에요. 날짜는 'YYYY-MM-DD' 문자열(dateKey)로 다뤄요.
export const MINUTE = 60000
export const SERVICE_TIME_ZONE = 'Asia/Seoul'
export const WEEKDAYS = ['월', '화', '수', '목', '금', '토', '일']

export const dayFormatter = new Intl.DateTimeFormat('ko-KR', { month: 'long', day: 'numeric' })
export const longDayFormatter = new Intl.DateTimeFormat('ko-KR', {
  month: 'long',
  day: 'numeric',
  weekday: 'short',
})
export const monthFormatter = new Intl.DateTimeFormat('ko-KR', { year: 'numeric', month: 'long' })
const yearDayFormatter = new Intl.DateTimeFormat('ko-KR', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
})

const serviceHourFormatter = new Intl.DateTimeFormat('en-GB', {
  timeZone: SERVICE_TIME_ZONE,
  hour: '2-digit',
  hourCycle: 'h23',
})

/**
 * 한국 시각의 하루 시간대
 * 1. 기기 시간대와 관계없이 한국 시각의 시(0~23) 계산
 * 2. 05~10시 새벽(dawn), 10~16시 낮(day), 16~21시 저녁(evening), 나머지 밤(night)
 */
export function dayPeriod(date = new Date()) {
  const hour = Number(serviceHourFormatter.format(date))
  if (hour < 5 || hour >= 21) return 'night'
  if (hour < 10) return 'dawn'
  return hour < 16 ? 'day' : 'evening'
}

export function dateKey(date = new Date()) {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return date.getFullYear() + '-' + month + '-' + day
}

// 정오로 잡아 두면 서머타임이 있는 지역에서도 날짜가 밀리지 않아요.
export function localDate(key) {
  return new Date(key + 'T12:00:00')
}

export function shiftDate(key, days) {
  const date = localDate(key)
  date.setDate(date.getDate() + days)
  return dateKey(date)
}

// 주는 월요일에 시작해요.
export function startOfWeek(key) {
  return shiftDate(key, -((localDate(key).getDay() + 6) % 7))
}

export function dateRange(key, days) {
  return Array.from({ length: days }, (_, day) => shiftDate(key, day))
}

export function shiftMonth(day, months = 0) {
  const month = localDate(day.slice(0, 7) + '-01')
  month.setMonth(month.getMonth() + months)
  return dateKey(month)
}

export function monthBounds(day) {
  const from = shiftMonth(day)
  return { from, to: shiftDate(shiftMonth(from, 1), -1) }
}

export function weekBounds(day) {
  const from = startOfWeek(day)
  return { from, to: shiftDate(from, 6) }
}

// 그날부터 그 주 일요일까지예요.
export function restOfWeek(day) {
  return dateRange(startOfWeek(day), 7).filter((date) => date >= day)
}

export function daysBetween(from, to) {
  return Math.round((Date.parse(to) - Date.parse(from)) / 86400000)
}

/** 분 → 'HH:MM' (1440분은 다음 날 0시) */
export function formatTime(value) {
  if (value === 1440) return '00:00'
  return String(Math.floor(value / 60)).padStart(2, '0') + ':' + String(value % 60).padStart(2, '0')
}

/** 'HH:MM' → 분 */
export function timeMinutes(time) {
  const [hour, mins] = time.split(':').map(Number)
  return hour * 60 + mins
}

/** 종료 시각의 '00:00'은 자정(1440분)으로 봐요. */
export function endMinutes(time) {
  return time === '00:00' ? 1440 : timeMinutes(time)
}

/** 밀리초 → '1시간 26분', '45초', '0분' */
export function formatDuration(milliseconds) {
  const seconds = Math.floor(milliseconds / 1000)
  const minutes = Math.floor(seconds / 60)
  if (!minutes) return seconds ? seconds + '초' : '0분'
  const hours = Math.floor(minutes / 60)
  return [hours && hours + '시간', minutes % 60 && (minutes % 60) + '분'].filter(Boolean).join(' ')
}

/** 밀리초 → '3:24'(시:분). 좁은 차트 칸용 짧은 표기, 1분 미만은 '45초' */
export function formatClock(milliseconds) {
  const minutes = Math.floor(milliseconds / 60000)
  if (!minutes) return formatDuration(milliseconds)
  return Math.floor(minutes / 60) + ':' + String(minutes % 60).padStart(2, '0')
}

/** 밀리초 → 'MM:SS' (수련 중 경과 시간) */
export function formatElapsed(milliseconds) {
  const total = Math.floor(milliseconds / 1000)
  const minutes = String(Math.floor(total / 60)).padStart(2, '0')
  const seconds = String(total % 60).padStart(2, '0')
  return minutes + ':' + seconds
}

/** 기록 시각을 지정한 시간대의 날짜로 변환 */
export function zonedDateKey(timestamp, timeZone) {
  return new Intl.DateTimeFormat('sv-SE', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(timestamp)
}

export function clockFormatter(timeZone, withSeconds = false) {
  return new Intl.DateTimeFormat('en-GB', {
    timeZone,
    hour: '2-digit',
    minute: '2-digit',
    ...(withSeconds ? { second: '2-digit' } : {}),
    hourCycle: 'h23',
  })
}

/** 통계 기간 제목: 주간·직접 선택은 날짜 범위, 월간은 'YYYY년 M월' */
export function intervalLabel({ from, to }, today, period) {
  if (period === 'month') return monthFormatter.format(localDate(from))
  const year = today.slice(0, 4)
  const showYear = from.slice(0, 4) !== year || to.slice(0, 4) !== year
  const formatter = showYear ? yearDayFormatter : dayFormatter
  const label = formatter.format(localDate(from))
  return from === to ? label : label + ' ~ ' + formatter.format(localDate(to))
}
