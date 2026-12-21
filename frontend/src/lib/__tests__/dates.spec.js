import { describe, expect, it } from 'vitest'
import {
  dateRange,
  endMinutes,
  formatClock,
  formatDuration,
  formatElapsed,
  formatTime,
  intervalLabel,
  monthBounds,
  shiftDate,
  shiftMonth,
  startOfWeek,
  timeMinutes,
  weekBounds,
  zonedDateKey,
} from '../dates'

describe('formatDuration', () => {
  it('시간과 분으로 읽고, 1분이 안 되면 초로 보여 줘요', () => {
    expect(formatDuration(0)).toBe('0분')
    expect(formatDuration(45_000)).toBe('45초')
    expect(formatDuration(60_000)).toBe('1분')
    expect(formatDuration(86 * 60_000)).toBe('1시간 26분')
    expect(formatDuration(120 * 60_000)).toBe('2시간')
  })
})

describe('formatClock', () => {
  it('차트 칸에 맞게 시:분으로 줄이고, 1분이 안 되면 초로 보여 줘요', () => {
    expect(formatClock(45_000)).toBe('45초')
    expect(formatClock(16 * 60_000)).toBe('0:16')
    expect(formatClock(204 * 60_000)).toBe('3:24')
    expect(formatClock(300 * 60_000)).toBe('5:00')
  })
})

describe('formatElapsed', () => {
  it('수련 경과를 MM:SS로 보여 줘요', () => {
    expect(formatElapsed(0)).toBe('00:00')
    expect(formatElapsed(65_400)).toBe('01:05')
    expect(formatElapsed(50 * 60_000)).toBe('50:00')
  })
})

describe('시각 계산', () => {
  it('분과 HH:MM을 오가고, 종료 00:00은 자정으로 봐요', () => {
    expect(formatTime(570)).toBe('09:30')
    expect(formatTime(1440)).toBe('00:00')
    expect(timeMinutes('16:20')).toBe(980)
    expect(endMinutes('00:00')).toBe(1440)
    expect(endMinutes('23:10')).toBe(1390)
  })
})

describe('날짜 계산', () => {
  it('주는 월요일에 시작해요', () => {
    expect(startOfWeek('2026-12-02')).toBe('2026-11-30')
    expect(startOfWeek('2026-12-06')).toBe('2026-11-30')
    expect(startOfWeek('2026-11-30')).toBe('2026-11-30')
    expect(weekBounds('2026-12-02')).toEqual({ from: '2026-11-30', to: '2026-12-06' })
  })

  it('날짜와 달을 앞뒤로 옮겨요', () => {
    expect(shiftDate('2026-12-31', 1)).toBe('2027-01-01')
    expect(shiftMonth('2026-12-15', 1)).toBe('2027-01-01')
    expect(shiftMonth('2026-03-31', -1)).toBe('2026-02-01')
    expect(monthBounds('2026-02-10')).toEqual({ from: '2026-02-01', to: '2026-02-28' })
    expect(dateRange('2026-12-30', 3)).toEqual(['2026-12-30', '2026-12-31', '2027-01-01'])
  })

  it('기록 시각을 집계 시간대의 날짜로 바꿔요', () => {
    const lateNightUtc = Date.parse('2026-12-02T16:30:00Z')
    expect(zonedDateKey(lateNightUtc, 'Asia/Seoul')).toBe('2026-12-03')
    expect(zonedDateKey(lateNightUtc, 'UTC')).toBe('2026-12-02')
  })

  it('통계 기간 제목은 다른 해일 때만 연도를 붙여요', () => {
    expect(intervalLabel({ from: '2026-11-30', to: '2026-12-06' }, '2026-12-02', 'week')).toBe(
      '11월 30일 ~ 12월 6일',
    )
    expect(intervalLabel({ from: '2026-12-01', to: '2026-12-31' }, '2026-12-02', 'month')).toBe(
      '2026년 12월',
    )
    expect(intervalLabel({ from: '2025-12-29', to: '2026-01-04' }, '2026-01-02', 'range')).toBe(
      '2025년 12월 29일 ~ 2026년 1월 4일',
    )
  })
})
