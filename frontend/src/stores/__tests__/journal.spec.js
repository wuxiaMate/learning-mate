import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { getDailyGoals, putTodayDailyGoal } from '@/api/users'
import { JOURNAL_STORAGE_KEY, SAMPLE_TIMELAPSE, useJournalStore } from '../journal'

vi.mock('@/api/users', () => ({ getDailyGoals: vi.fn(), putTodayDailyGoal: vi.fn() }))

const MINUTE = 60_000
const TODAY = '2026-12-02'

function loadJournal(owner = '7') {
  const journal = useJournalStore()
  journal.load(owner)
  return journal
}

beforeEach(() => {
  setActivePinia(createPinia())
  localStorage.clear()
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2026-12-02T13:00:00+09:00'))
  vi.mocked(getDailyGoals).mockResolvedValue([{ effectiveFrom: '2026-11-30', goalMinutes: 120 }])
})

afterEach(() => {
  vi.useRealTimers()
})

describe('불러오기', () => {
  it('처음이면 시안의 예시 계획·기록·시험으로 시작하고 바로 저장해요', () => {
    const journal = loadJournal()
    expect(journal.plans).toHaveLength(8)
    expect(journal.records).toHaveLength(5)
    expect(journal.exams.map((exam) => [exam.name, exam.date])).toEqual([
      ['정보처리기사', '2026-12-13'],
      ['토익', '2026-12-20'],
    ])
    expect(journal.groups.subject.map((item) => item.name)).toEqual([
      '데이터베이스',
      '알고리즘',
      '영어',
    ])
    expect(journal.records.filter((record) => record.timelapse === SAMPLE_TIMELAPSE)).toHaveLength(
      1,
    )
    expect(journal.settings.trainingSetup).toBeUndefined()
    expect(JSON.parse(localStorage.getItem(JOURNAL_STORAGE_KEY + ':7')).plans).toHaveLength(8)
  })

  it('예전 설정을 읽을 때 수련 환경과 기기 설정을 보존해요', () => {
    const trainingSetup = { prepare: { environment: { place: 'waterfall' } } }
    localStorage.setItem(
      JOURNAL_STORAGE_KEY + ':7',
      JSON.stringify({
        exams: [],
        settings: { goal: 60, timezone: 'UTC', away: 5, contrast: true, trainingSetup },
      }),
    )
    const journal = loadJournal()
    expect(journal.settings.trainingSetup).toEqual(trainingSetup)
    expect(JSON.parse(localStorage.getItem(JOURNAL_STORAGE_KEY + ':7')).settings).toEqual({
      trainingSetup,
      contrast: true,
      away: 5,
      autoResume: true,
    })
  })

  it('사용자마다 따로 저장해요', () => {
    const journal = loadJournal('7')
    journal.submitPlan({ name: '새 계획', date: TODAY, time: '07:00', end: '07:30', minutes: 30 })
    expect(journal.plans).toHaveLength(9)

    setActivePinia(createPinia())
    expect(loadJournal('8').plans).toHaveLength(8)
    setActivePinia(createPinia())
    expect(loadJournal('7').plans).toHaveLength(9)
  })
})

describe('계획', () => {
  it('저장하면 새 과목을 과목 목록에 더해요', () => {
    const journal = loadJournal()
    const result = journal.submitPlan({
      name: '  운영체제 정리 ',
      subject: '운영체제',
      date: TODAY,
      time: '07:00',
      end: '07:40',
      minutes: '40',
      exam: '',
    })
    expect(result.ok).toBe(true)
    expect(result.plan).toMatchObject({ name: '운영체제 정리', minutes: 40, completed: false })
    expect(result.plan.id).toMatch(/^plan-/)
    expect(journal.groups.subject.map((item) => item.name)).toContain('운영체제')
  })

  it('할 일 이름이 비면 저장하지 않아요', () => {
    const journal = loadJournal()
    expect(
      journal.submitPlan({ name: '  ', date: TODAY, time: '07:00', end: '07:40', minutes: 40 }),
    ).toEqual({
      ok: false,
      nameError: '할 일을 적어 주세요.',
    })
  })

  it('겹치는 일정을 알리고 가까운 빈 시각을 제안해요', () => {
    const journal = loadJournal()
    const result = journal.submitPlan({
      name: '겹침',
      date: TODAY,
      time: '14:30',
      end: '15:20',
      minutes: 50,
    })
    expect(result.ok).toBe(false)
    expect(result.conflict).toEqual({
      message: '‘정규화 개념 정리’ (14:00–14:50)과 시간이 겹쳐요.',
      suggestion: '14:50',
    })
  })

  it('시작·종료 시각과 목표 순공이 맞지 않으면 알려 줘요', () => {
    const journal = loadJournal()
    expect(
      journal.submitPlan({ name: 'A', date: TODAY, time: '15:00', end: '14:00', minutes: 30 })
        .conflict,
    ).toEqual({ message: '종료 시각은 시작보다 뒤로 잡아 주세요.', suggestion: null })
    expect(
      journal.submitPlan({ name: 'A', date: TODAY, time: '15:00', end: '15:30', minutes: 50 })
        .conflict,
    ).toEqual({ message: '목표 순공은 일정 시간 안에서 정해 주세요.', suggestion: null })
  })

  it('수정할 때는 자기 자신과 겹치는 것을 따지지 않아요', () => {
    const journal = loadJournal()
    const result = journal.submitPlan(
      {
        name: '정규화 개념 복습',
        date: TODAY,
        time: '14:00',
        end: '14:50',
        minutes: 50,
        subject: '데이터베이스',
      },
      'db',
    )
    expect(result.ok).toBe(true)
    expect(journal.getPlan('db').name).toBe('정규화 개념 복습')
    expect(journal.plans).toHaveLength(8)
  })

  it('삭제·완료 처리와 다음 계획을 찾아요', () => {
    const journal = loadJournal()
    expect(journal.nextPlan('morning-db').id).toBe('db')
    expect(journal.nextPlan('db').id).toBe('dp')
    journal.completePlan('dp')
    expect(journal.getPlan('dp').completed).toBe(true)
    expect(journal.nextPlan('db').id).toBe('rc')
    expect(journal.removePlan('rc')).toBe(true)
    expect(journal.removePlan('rc')).toBe(false)
    expect(journal.nextPlan('db')).toBeUndefined()
  })

  it('계획 상태: 수련 중, 완료, 현재 일정, 예정', () => {
    const journal = loadJournal()
    expect(journal.planStatus(journal.getPlan('db'), 'db')).toBe('수련 중')
    expect(journal.planStatus(journal.getPlan('morning-db'))).toBe('완료')
    vi.setSystemTime(new Date('2026-12-02T14:10:00+09:00'))
    expect(journal.planStatus(journal.getPlan('db'))).toBe('현재 일정')
    expect(journal.planStatus(journal.getPlan('dp'))).toBe('예정')
  })

  it('저장소에 쓰지 못하면 되돌려요', () => {
    const journal = loadJournal()
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('quota')
    })
    const result = journal.submitPlan({
      name: '실패',
      subject: '새 과목',
      date: TODAY,
      time: '07:00',
      end: '07:30',
      minutes: 30,
    })
    expect(result.conflict.message).toBe('계획을 저장하지 못했어요. 다시 시도해 주세요.')
    expect(journal.plans).toHaveLength(8)
    expect(journal.groups.subject).toHaveLength(3)
  })
})

describe('과목', () => {
  it('이름을 바꾸면 계획과 기록도 함께 바꾸고, 삭제하면 계획에서만 비워요', () => {
    const journal = loadJournal()
    expect(journal.applyCatalog({ index: '0', name: 'DB', color: '남색' })).toEqual({ ok: true })
    expect(journal.groups.subject[0]).toEqual({ name: 'DB', color: '남색' })
    expect(journal.plans.filter((plan) => plan.subject === 'DB')).toHaveLength(4)
    expect(journal.records.filter((record) => record.subject === 'DB')).toHaveLength(4)

    expect(journal.applyCatalog({ index: '1', name: 'DB' })).toEqual({
      ok: false,
      error: '같은 이름이 있어요.',
    })
    expect(journal.applyCatalog({ index: '', name: ' ' })).toEqual({
      ok: false,
      error: '과목 이름을 적어 주세요.',
    })

    expect(journal.applyCatalog({ index: '0' }, true)).toEqual({ ok: true })
    expect(journal.groups.subject.map((item) => item.name)).toEqual(['알고리즘', '영어'])
    expect(journal.plans.filter((plan) => plan.subject === 'DB')).toHaveLength(0)
    expect(journal.records.filter((record) => record.subject === 'DB')).toHaveLength(4)
  })

  it('새 과목을 추가해요', () => {
    const journal = loadJournal()
    expect(journal.applyCatalog({ name: '운영체제', color: '황토' }).ok).toBe(true)
    expect(journal.groups.subject.at(-1)).toEqual({ name: '운영체제', color: '황토' })
  })
})

describe('기록', () => {
  it('기록을 고치고 새 태그를 태그 목록에 더해요', () => {
    const journal = loadJournal()
    expect(journal.updateRecord(0, { name: ' ', subject: '', tag: '', exam: '' })).toEqual({
      ok: false,
      nameError: '수련 이름을 적어 주세요.',
    })
    expect(journal.updateRecord(99, { name: 'x' })).toEqual({
      ok: false,
      error: '수련 기록을 찾을 수 없어요.',
    })
    expect(
      journal.updateRecord(0, {
        name: ' DB 기출 2회차 ',
        subject: '데이터베이스',
        tag: '오답',
        exam: 'sql',
      }).ok,
    ).toBe(true)
    expect(journal.records[0]).toMatchObject({ name: 'DB 기출 2회차', tag: '오답' })
    expect(journal.groups.tag.map((item) => item.name)).toContain('오답')
  })

  it('1초가 안 되는 수련은 남기지 않고, 같은 기록은 두 번 넣지 않아요', () => {
    const journal = loadJournal()
    expect(journal.addRecord({ name: '짧음', duration: 500, startedAt: Date.now() })).toBe(true)
    expect(journal.records).toHaveLength(5)
    const entry = { name: '새 기록', subject: '', duration: 5 * MINUTE, startedAt: Date.now() }
    expect(journal.addRecord(entry)).toBe(true)
    expect(journal.addRecord(entry)).toBe(true)
    expect(journal.records).toHaveLength(6)
  })

  it('타임랩스 영상만 지워요', () => {
    const journal = loadJournal()
    const index = journal.records.findIndex((record) => journal.hasTimelapse(record))
    expect(journal.removeRecordVideo(index)).toBe(true)
    expect(journal.hasTimelapse(journal.records[index])).toBe(false)
    expect(journal.removeRecordVideo(index)).toBe(false)
    expect(journal.records).toHaveLength(5)
  })
})

describe('수련 현황', () => {
  it('오늘 순공, 남은 목표, 이번 주 누적, 연속 수련, 오늘 계획을 셈해요', async () => {
    const journal = loadJournal()
    await journal.refreshDailyGoals()
    const overview = journal.overview()
    expect(overview.duration).toBe(86 * MINUTE)
    expect(overview.remaining).toBe('목표까지 34분')
    expect(overview.goalLabel).toBe('오늘 목표 2시간')
    expect(overview.totals).toEqual([
      ['이번 주 누적', '2시간 54분'],
      ['연속 수련', '0일'],
      ['오늘 계획', '2/5 완료'],
    ])
  })

  it('진행 중인 수련은 오늘과 이번 주에 한 번씩 더해요', async () => {
    const journal = loadJournal()
    await journal.refreshDailyGoals()
    const session = { startedAt: Date.now(), target: 50 * MINUTE }
    const overview = journal.overview(session, 60 * MINUTE)
    expect(overview.duration).toBe(136 * MINUTE)
    expect(overview.remaining).toBe('오늘 목표 달성')
    expect(overview.totals[0]).toEqual(['이번 주 누적', '3시간 44분'])
  })

  it('서버가 돌려준 날짜의 목표만 덮어쓰고 연속 달성일을 다시 계산해요', async () => {
    vi.mocked(getDailyGoals).mockResolvedValue([
      { effectiveFrom: '2026-12-01', goalMinutes: 70 },
      { effectiveFrom: TODAY, goalMinutes: 120 },
    ])
    const journal = loadJournal()
    await journal.refreshDailyGoals()

    expect(journal.goalForDate('2026-11-30')).toBeNull()
    expect(journal.overview().totals[1]).toEqual(['연속 수련', '1일'])

    vi.mocked(putTodayDailyGoal).mockResolvedValue({ effectiveFrom: TODAY, goalMinutes: 60 })
    await journal.saveTodayGoal(60)

    expect(journal.goalForDate('2026-12-01')).toBe(70)
    expect(journal.todayGoalMinutes).toBe(60)
    expect(journal.overview().totals[1]).toEqual(['연속 수련', '2일'])
  })

  it('시간대별 순공은 집계 시간대의 시작 시각으로 나눠요', () => {
    const journal = loadJournal()
    expect(journal.timeBuckets()).toEqual([
      ['오전 06–12시', 86 * MINUTE],
      ['오후 12–18시', 43 * MINUTE],
      ['저녁 18–24시', 45 * MINUTE],
      ['심야 00–06시', 0],
    ])
  })
})
