import { MINUTE, SERVICE_TIME_ZONE, clockFormatter, startOfWeek, zonedDateKey } from './dates.js'
import catalog from '../../../backend/src/main/resources/quest/catalog-v1.json' with { type: 'json' }

// 퀘스트 조회 API 연결 전까지 서버 리소스의 목록과 추첨 수를 그대로 사용한다.
export const { drawCount: DAILY_COUNT, quests: DAILY_QUESTS } = catalog.daily
export const { drawCount: WEEKLY_COUNT, quests: WEEKLY_QUESTS } = catalog.weekly

// 조회 API 연결 전 화면용 기록이다. 서버 보상의 근거로 사용하지 않는다.
const kstClock = clockFormatter(SERVICE_TIME_ZONE)
export function questWeekRecords(records, today) {
  const from = startOfWeek(today)
  return records
    .filter(
      (record) => (!record.status || record.status === 'ENDED') && record.duration >= 30 * MINUTE,
    )
    .map((record) => {
      // 기존 예시 기록에는 종료 시각이 없어 시작 시각과 순공으로 계산한다.
      const start = new Date(record.startedAt).getTime()
      const end = record.endedAt ? new Date(record.endedAt).getTime() : start + record.duration
      return { ...record, day: zonedDateKey(end, SERVICE_TIME_ZONE), time: kstClock.format(start) }
    })
    .filter(({ day }) => day >= from && day <= today)
}

/**
 * 문자열 시드 기반 난수 생성기
 * 1. 시드 문자열을 32비트 해시로 변환
 * 2. mulberry32 방식으로 0~1 난수 반환 함수 생성
 */
function seededRandom(seed) {
  let hash = 1779033703
  for (const char of seed) hash = Math.imul(hash ^ char.charCodeAt(0), 3432918353)
  return () => {
    hash = (hash + 0x6d2b79f5) | 0
    let value = Math.imul(hash ^ (hash >>> 15), 1 | hash)
    value = (value + Math.imul(value ^ (value >>> 7), 61 | value)) ^ value
    return ((value ^ (value >>> 14)) >>> 0) / 4294967296
  }
}

/**
 * 시드 기준 고정 추첨
 * 1. 시드 난수로 목록을 섞음 (Fisher–Yates)
 * 2. 앞에서부터 count개를 원래 순서대로 반환
 */
export function pickQuests(pool, count, seed) {
  const random = seededRandom(seed)
  const order = pool.map((_, index) => index)
  for (let index = order.length - 1; index > 0; index--) {
    const swap = Math.floor(random() * (index + 1))
    ;[order[index], order[swap]] = [order[swap], order[index]]
  }
  return order
    .slice(0, count)
    .sort((a, b) => a - b)
    .map((index) => pool[index])
}

/**
 * 퀘스트 진행 상태
 * 1. 지표 값이 없으면 0으로 처리
 * 2. 목표를 넘으면 목표로 자르고 완료 표시
 */
export function questProgress(quest, metrics) {
  const current = Math.min(metrics[quest.metric] ?? 0, quest.goal)
  return { ...quest, current, done: current >= quest.goal, ratio: current / quest.goal }
}

export function questValue(quest, value) {
  return quest.metric.endsWith('Minutes') ? `${value}/${quest.goal}분` : `${value}/${quest.goal}`
}
