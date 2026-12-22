import { daysBetween, shiftDate, weekBounds } from '@/lib/dates'

/**
 * 학습 에이전트가 정한 단원 순서
 * - 진도와 마찬가지로 서버에 저장하지 않고 시험마다 하나씩 이 기기에만 남긴다
 */
const orderKey = (owner, examId) => `study-order:${owner}:${examId}`

// 시험이 2주보다 많이 남으면 마지막 한 주는 새 단원 없이 복습한다.
const REVIEW_DAYS = 7
const REVIEW_FROM = 14

/** 시험의 단원 순서 읽기, 정하지 않았거나 읽을 수 없으면 null */
export function loadOrder(owner, examId) {
  try {
    const saved = JSON.parse(localStorage.getItem(orderKey(owner, examId)))
    return saved?.start && Array.isArray(saved.unitKeys) ? saved : null
  } catch {
    return null
  }
}

export function saveOrder(owner, examId, order) {
  try {
    localStorage.setItem(orderKey(owner, examId), JSON.stringify(order))
  } catch {
    // 저장하지 못해도 이번에 정한 순서는 볼 수 있다.
  }
}

/** 새 단원을 공부할 날 수와 마지막 복습 여부 */
export function studyDays(start, examDate) {
  const days = Math.max(1, daysBetween(start, examDate))
  return days > REVIEW_FROM ? { days: days - REVIEW_DAYS, review: true } : { days, review: false }
}

/**
 * 단원 순서를 주별로 나누기
 * 1. 정한 날부터 시험 전까지 단원을 고르게 나누고 월요일~일요일로 묶음 (첫 주는 정한 날~일요일)
 * 2. 완료하지 못하고 지난 주 단원은 이번 주로 옮김
 * 3. 이번 주는 볼 단원이 없어도 포함하고, 지난 주는 제외
 */
export function orderWeeks(units, { start, examDate, today }) {
  const { days } = studyDays(start, examDate)
  const current = weekBounds(today).from
  const weeks = new Map([[current, []]])
  units.forEach((unit, index) => {
    const planned = weekBounds(shiftDate(start, Math.floor((index * days) / units.length))).from
    const late = planned < current && unit.state !== 'done'
    const from = late ? current : planned
    if (from < current) return
    if (!weeks.has(from)) weeks.set(from, [])
    weeks.get(from).push({ ...unit, number: index + 1, late })
  })
  const eve = shiftDate(examDate, -1)
  const lastDay = eve < today ? today : eve
  return [...weeks]
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([from, items]) => {
      const { to } = weekBounds(from)
      return {
        from: from < start ? start : from,
        to: to > lastDay && lastDay >= from ? lastDay : to,
        items,
      }
    })
}
