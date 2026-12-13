# 목록과 필터 회귀 테스트

[원본 파일](../../../frontend/src/lib/__tests__/quests.spec.js) · [개발 계획](../기능별-개발-계획.md) · [확정 정책](../결정사항.md)

7개·40개 후보와 4개·15개 추첨, 코드 고유성, 목표와 보상의 정수 조건, 삭제 과제 제외를 확인한다. 자정을 넘긴 회차의 입관 시각과 종료일, 1,799초와 1,800초 경계, 진행 중·폐기 회차 제외를 검증한다.

```javascript
import { describe, expect, it } from 'vitest'
import {
  DAILY_COUNT,
  DAILY_QUESTS,
  WEEKLY_COUNT,
  WEEKLY_QUESTS,
  pickQuests,
  questWeekRecords,
} from '../quests'

// 수정 — 확정한 목록과 시간 경계 검증
describe('퀘스트 목록 v1', () => {
  it('기간별 후보 수와 추첨 수를 유지한다', () => {
    expect(DAILY_QUESTS).toHaveLength(7)
    expect(DAILY_COUNT).toBe(4)
    expect(WEEKLY_QUESTS).toHaveLength(40)
    expect(WEEKLY_COUNT).toBe(15)
  })

  it('수령 코드가 고유하고 목표와 보상은 양의 정수다', () => {
    const ids = new Set()
    for (const [pool, prefix] of [
      [DAILY_QUESTS, 'd-'],
      [WEEKLY_QUESTS, 'w-'],
    ]) {
      for (const { id, title, metric, goal, reward } of pool) {
        expect(id.startsWith(prefix)).toBe(true)
        expect(id.length).toBeLessThanOrEqual(30)
        expect(ids.has(id)).toBe(false)
        ids.add(id)
        expect(title.trim()).not.toBe('')
        expect(metric.trim()).not.toBe('')
        for (const value of [goal, reward]) {
          expect(Number.isInteger(value)).toBe(true)
          expect(value).toBeGreaterThan(0)
        }
      }
    }
  })

  it('제외한 계획과 타임랩스를 뽑지 않고 같은 기간에는 같은 순서로 표시한다', () => {
    for (const [pool, count, seed] of [
      [DAILY_QUESTS, DAILY_COUNT, 'daily:2026-12-13'],
      [WEEKLY_QUESTS, WEEKLY_COUNT, 'weekly:2026-12-07'],
    ]) {
      expect(pool.some(({ metric }) => /Plans|Timelapse/.test(metric))).toBe(false)
      const drawn = pickQuests(pool, count, seed)
      expect(new Set(drawn.map(({ id }) => id)).size).toBe(count)
      expect(pickQuests(pool, count, seed)).toEqual(drawn)
    }
  })

  it('한 회차 순공 30분부터 인정하고 입관 시각과 종료일은 한국 시간으로 구분한다', () => {
    const entry = {
      status: 'ENDED',
      startedAt: '2026-12-13T12:00:00Z',
      endedAt: '2026-12-13T15:05:00Z',
      duration: 1800000,
    }
    const records = [
      entry,
      { ...entry, duration: 1799000 },
      { ...entry, status: 'ACTIVE' },
      { ...entry, status: 'DISCARDED' },
    ]
    expect(questWeekRecords(records, '2026-12-13')).toEqual([])
    expect(questWeekRecords(records, '2026-12-14')).toEqual([
      { ...entry, day: '2026-12-14', time: '21:00' },
    ])
  })
})
```
