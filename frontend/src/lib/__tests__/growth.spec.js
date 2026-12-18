import { expect, it } from 'vitest'
import { growthStage, realmMotions, tierPower } from '../growth'

it('경지 구간을 3등분해 백엔드와 같은 내공에서 하수·중수·고수로 오른다', () => {
  expect(tierPower(0, 1)).toBe(334)
  expect(tierPower(0, 2)).toBe(667)
  expect(tierPower(1, 1)).toBe(1667)
  expect(growthStage(333).label).toBe('하수')
  expect(growthStage(334).label).toBe('중수')
  expect(growthStage(666).label).toBe('중수')
  expect(growthStage(667).label).toBe('고수')
})

it('고수 다음은 다음 경지 하수, 최종 경지 고수면 다음 단계가 없다', () => {
  expect(growthStage(900).next).toMatchObject({ index: 1, label: '하수', at: 1000 })
  expect(growthStage(500).next).toMatchObject({ index: 0, label: '고수', at: 667 })
  expect(growthStage(120_000).next).toBeNull()
})

it('하수·중수·고수에 도달할 때마다 동작을 하나씩 익힌다', () => {
  const learned = (power) => realmMotions(growthStage(power)).filter((motion) => motion.learned)
  expect(learned(0)).toHaveLength(1)
  expect(learned(334)).toHaveLength(2)
  expect(learned(667)).toHaveLength(3)
})
