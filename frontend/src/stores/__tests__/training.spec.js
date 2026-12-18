import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useJournalStore } from '../journal'
import { SESSION_STORAGE_KEY, rewardNote, trainingReward, useTrainingStore } from '../training'
import { useYardStore } from '../yard'

const MINUTE = 60_000

function labels(session) {
  return session.events.map((event) => event.label)
}

beforeEach(() => {
  setActivePinia(createPinia())
  localStorage.clear()
  vi.useFakeTimers({
    toFake: ['Date', 'performance', 'setInterval', 'clearInterval', 'setTimeout', 'clearTimeout'],
  })
  vi.setSystemTime(new Date('2026-12-02T13:00:00+09:00'))
  useJournalStore().load('7')
})

afterEach(() => {
  useTrainingStore().suspend()
  vi.useRealTimers()
})

describe('내공 보상', () => {
  it('폐관 수련은 70% 미만이면 0.5배, 목표를 채우면 1.2배예요', () => {
    expect(trainingReward(34 * MINUTE, 50 * MINUTE)).toEqual({
      reward: 17,
      bonus: 0,
      penalized: true,
    })
    expect(trainingReward(35 * MINUTE, 50 * MINUTE)).toEqual({
      reward: 35,
      bonus: 0,
      penalized: false,
    })
    expect(trainingReward(50 * MINUTE, 50 * MINUTE)).toEqual({
      reward: 60,
      bonus: 10,
      penalized: false,
    })
    expect(trainingReward(42 * MINUTE, null)).toEqual({ reward: 42, bonus: 0, penalized: false })
    expect(rewardNote({ penalized: true })).toBe(' (패널티 0.5배)')
    expect(rewardNote({ bonus: 10 })).toBe(' (폐관 보너스 +10)')
    expect(rewardNote({})).toBe('')
  })
})

describe('수련 진행', () => {
  it('일시정지한 동안은 순공에 넣지 않아요', () => {
    const training = useTrainingStore()
    training.start({ name: '폐관 수련', subject: '알고리즘', target: 50 * MINUTE, environment: {} })
    expect(training.sceneActive).toBe(true)
    vi.advanceTimersByTime(10 * MINUTE)
    expect(training.currentElapsed()).toBe(10 * MINUTE)

    training.togglePause()
    vi.advanceTimersByTime(5 * MINUTE)
    expect(training.paused).toBe(true)
    expect(training.currentElapsed()).toBe(10 * MINUTE)

    training.togglePause()
    vi.advanceTimersByTime(MINUTE)
    expect(training.currentElapsed()).toBe(11 * MINUTE)
    expect(labels(training.session)).toEqual(['수련 시작', '수동 일시정지', '수련 재개'])
  })

  it('목표 시간을 채운 뒤에도 계속 재고 목표 달성은 한 번 남겨요', () => {
    const training = useTrainingStore()
    training.start({ name: '폐관 수련', subject: '알고리즘', target: MINUTE, environment: {} })
    vi.advanceTimersByTime(MINUTE + 1000)
    expect(training.achieved).toBe(true)
    expect(training.session.started).not.toBeNull()
    expect(training.currentElapsed()).toBe(MINUTE + 1000)
    expect(labels(training.session)).toEqual(['수련 시작', '목표 달성'])
    training.togglePause()
    expect(training.session.started).toBeNull()
  })

  it('수련 중 카메라가 끊기면 기존 순공에서 멈춰요', () => {
    const training = useTrainingStore()
    const track = new EventTarget()
    training.start({ name: '운기 조식', environment: {} })
    training.attachCamera({
      getTracks: () => [],
      getVideoTracks: () => [track],
    })
    vi.advanceTimersByTime(3000)
    track.dispatchEvent(new Event('ended'))
    vi.advanceTimersByTime(6000)
    expect(training.cameraLost).toBe(true)
    expect(training.currentElapsed()).toBe(3000)
    expect(labels(training.session)).toEqual(['수련 시작', '카메라 연결 끊김'])
  })

  it('운기 조식은 목표 없이 계속 재요', () => {
    const training = useTrainingStore()
    training.start({ name: '운기 조식', subject: '자유 수련', target: null, environment: {} })
    vi.advanceTimersByTime(200 * MINUTE)
    expect(training.breathing).toBe(true)
    expect(training.achieved).toBe(false)
    expect(training.currentElapsed()).toBe(200 * MINUTE)
  })

  it('출관하면 실제 순공·보상·이벤트를 수련록에 남기고 저장해 둔 수련을 지워요', () => {
    const journal = useJournalStore()
    const training = useTrainingStore()
    training.start({
      name: '정규화 개념 정리',
      subject: '데이터베이스',
      tag: '개념',
      exam: 'sql',
      planId: 'db',
      target: 50 * MINUTE,
      environment: { place: 'cave' },
    })
    vi.advanceTimersByTime(50 * MINUTE)
    const result = training.finish()
    expect(result.saved).toBe(true)
    expect(journal.records).toHaveLength(6)
    expect(result.entry).toMatchObject({
      name: '정규화 개념 정리',
      duration: 50 * MINUTE,
      reward: 60,
      bonus: 10,
      penalized: false,
      planId: 'db',
    })
    expect(labels(result.entry)).toEqual(['수련 시작', '목표 달성', '출관'])
    expect(journal.records.indexOf(result.entry)).toBe(5)
    expect(training.session).toBeNull()
    expect(training.sceneActive).toBe(false)
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull()

    training.markPlanCompleted()
    expect(journal.getPlan('db').completed).toBe(true)
    expect(training.result.completed).toBe(true)
  })

  it('수련록에 저장하지 못하면 다시 저장할 수 있어요', () => {
    const journal = useJournalStore()
    const training = useTrainingStore()
    training.start({ name: '운기 조식', subject: '자유 수련', target: null, environment: {} })
    vi.advanceTimersByTime(3 * MINUTE)
    const setItem = vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('quota')
    })
    expect(training.finish().saved).toBe(false)
    expect(journal.records).toHaveLength(5)
    setItem.mockRestore()
    expect(training.retrySave()).toBe(true)
    expect(journal.records).toHaveLength(6)
  })
})

describe('복구', () => {
  it('새로고침하면 일시정지 상태로 되살리고 복구 대기를 남겨요', () => {
    const training = useTrainingStore()
    training.restore('7')
    training.start({ name: '폐관 수련', subject: '알고리즘', target: 50 * MINUTE, environment: {} })
    vi.advanceTimersByTime(6000)
    const saved = JSON.parse(localStorage.getItem(SESSION_STORAGE_KEY + ':7'))
    expect(saved.started).toBeNull()
    expect(saved.accumulated).toBeGreaterThanOrEqual(5000)

    setActivePinia(createPinia())
    const restored = useTrainingStore()
    restored.restore('7')
    expect(restored.session.name).toBe('폐관 수련')
    expect(restored.paused).toBe(true)
    expect(restored.sceneActive).toBe(false)
    expect(labels(restored.session).at(-1)).toBe('복구 대기 (일시정지)')
    restored.suspend()
  })

  it('로그아웃하면 수련을 멈춰 저장하고 화면에서 비워요', () => {
    const training = useTrainingStore()
    training.restore('7')
    training.start({ name: '폐관 수련', subject: '알고리즘', target: 50 * MINUTE, environment: {} })
    vi.advanceTimersByTime(2 * MINUTE)
    training.suspend()
    expect(training.session).toBeNull()
    const saved = JSON.parse(localStorage.getItem(SESSION_STORAGE_KEY + ':7'))
    expect(saved.accumulated).toBe(2 * MINUTE)
    expect(labels(saved).at(-1)).toBe('수동 일시정지')
  })
})

describe('두루마리 열기', () => {
  it('수련 중에 다시 준비를 열면 복구 화면으로 보내요', () => {
    const yard = useYardStore()
    const training = useTrainingStore()
    yard.openPanel('prepare')
    expect(yard.panel).toMatchObject({ open: true, name: 'prepare' })
    training.start({ name: '폐관 수련', subject: '알고리즘', target: 50 * MINUTE, environment: {} })
    yard.openPanel('breathing')
    expect(yard.panel.name).toBe('recovery')
    yard.openPanel('없는-화면')
    expect(yard.panel.name).toBe('recovery')
  })

  it('수련록 보기 상태는 다른 화면에 다녀와도 이어져요', () => {
    const yard = useYardStore()
    yard.openPanel('records')
    expect(yard.recordView).toMatchObject({ name: 'records', date: '2026-12-02', monthAll: false })
    yard.recordView.date = '2026-12-01'
    yard.recordView.monthAll = false
    yard.recordView.expanded = '2'
    yard.openPanel('record-detail', { record: '2', origin: 'records' })
    expect(yard.navCurrent).toBe('records')
    yard.openPanel('records', { origin: 'records' })
    expect(yard.recordView).toMatchObject({ date: '2026-12-01', monthAll: false, expanded: '2' })
    yard.openPanel('records', { recordDate: '2026-11-23' })
    expect(yard.recordView).toMatchObject({
      date: '2026-11-23',
      monthAll: false,
      expanded: undefined,
    })
  })

  it('왼쪽 탐색은 하위 화면의 주인 항목을 표시해요', () => {
    const yard = useYardStore()
    yard.openPanel('record-detail', { record: '0', origin: 'record-search' })
    expect(yard.navCurrent).toBe('record-search')
    expect(yard.navGroup).toBe('records')
    yard.openPanel('together-notice', { key: 'engineer' })
    expect(yard.navCurrent).toBe('together')
    yard.openPanel('taxonomy-edit')
    expect(yard.navCurrent).toBe('taxonomy')
    expect(yard.navGroup).toBe('training')
  })

  it('목표를 채운 수련도 출관 전까지 계속 이어갈 수 있어요', () => {
    const yard = useYardStore()
    const training = useTrainingStore()
    yard.startSession({ name: '폐관 수련', subject: '알고리즘', target: MINUTE, environment: {} })
    expect(yard.panel.open).toBe(false)
    vi.advanceTimersByTime(2 * MINUTE)
    training.visitYard()
    expect(training.sceneActive).toBe(false)
    expect(yard.resumeSession()).toBe(true)
    expect(training.sceneActive).toBe(true)
    expect(training.paused).toBe(false)
    expect(training.currentElapsed()).toBe(2 * MINUTE)
  })

  it('하던 수련으로 돌아가면 풍경을 띄우고 다시 재요', () => {
    const yard = useYardStore()
    const training = useTrainingStore()
    yard.startSession({
      name: '폐관 수련',
      subject: '알고리즘',
      target: 50 * MINUTE,
      environment: {},
    })
    vi.advanceTimersByTime(MINUTE)
    training.visitYard()
    expect(training.paused).toBe(true)
    yard.openPanel('prepare')
    expect(yard.panel.name).toBe('recovery')
    expect(yard.resumeSession()).toBe(true)
    expect(training.sceneActive).toBe(true)
    expect(training.paused).toBe(false)
    expect(yard.panel.open).toBe(false)
  })
})
