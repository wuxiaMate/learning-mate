import { computed, reactive, ref, watch } from 'vue'
import { defineStore } from 'pinia'
import { getDailyGoals, putTodayDailyGoal } from '@/api/users'
import { reconcileSubjectLink } from '@/lib/subjectLinks'
import { useExamStore } from '@/stores/exams'
import {
  MINUTE,
  SERVICE_TIME_ZONE,
  dateKey,
  endMinutes,
  formatDuration,
  formatTime,
  shiftDate,
  startOfWeek,
  timeMinutes,
  zonedDateKey,
} from '@/lib/dates'

/**
 * 수련 일정·수련록·시험·과목·하루 목표
 * - 계획·기록과 수련 환경은 사용자별로 브라우저에 저장
 * - 하루 목표와 날짜별 적용 이력은 서버에서 관리
 */
export const JOURNAL_STORAGE_KEY = 'learning-mate-pc-journal-v1'
export const SAMPLE_TIMELAPSE = 'study-example'
const DEFAULT_DAILY_GOAL_MINUTES = 120

function starterPlans(today) {
  return [
    ['morning-db', 'DB 기출 풀이', '데이터베이스', 0, '09:30', 40, 'sql', '기출', true],
    ['morning-algo', '자료구조 복습', '알고리즘', 0, '11:00', 50, '', '복습', true],
    ['db', '정규화 개념 정리', '데이터베이스', 0, '14:00', 50, 'sql', '개념'],
    ['dp', '백준 DP 3문제', '알고리즘', 0, '16:20', 40, '', '실전'],
    ['rc', '토익 RC 오답', '영어', 0, '20:00', 30, 'toeic', '복습'],
    ['sql', 'DB 기출 풀이', '데이터베이스', 1, '14:00', 40, 'sql', '기출'],
    ['practice', '정보처리기사 모의고사', '데이터베이스', 2, '16:00', 60, 'sql', '실전'],
    ['read', '알고리즘 복습', '알고리즘', 3, '15:00', 45, '', '복습'],
  ].map(([id, name, subject, offset, time, minutes, exam, tag, completed = false]) => ({
    id,
    name,
    subject,
    date: shiftDate(today, offset),
    time,
    minutes,
    exam,
    tag,
    completed,
  }))
}

function starterRecords(today) {
  return [
    ['DB 기출 풀이', '데이터베이스', 0, '09:30', 38, 38, 'camera', '기출', 'sql'],
    ['자료구조 복습', '알고리즘', 0, '11:00', 48, 48, 'manual', '복습', ''],
    ['JOIN 연습', '데이터베이스', -1, '19:20', 45, 45, 'manual', '실전', 'sql'],
    ['DB 정리', '데이터베이스', -1, '14:00', 43, 43, 'camera', '개념', 'sql'],
    ['데이터베이스 기출', '데이터베이스', -9, '14:10', 52, 52, 'manual', '기출', 'sql'],
  ].map(([name, subject, offset, time, minutes, reward, mode, tag, exam]) => ({
    name,
    subject,
    startedAt: new Date(shiftDate(today, offset) + 'T' + time + ':00+09:00').getTime(),
    duration: minutes * MINUTE,
    reward,
    mode,
    tag,
    exam,
  }))
}

function starterExams(today) {
  return [
    { id: 'sql', name: '정보처리기사', date: shiftDate(today, 11), subject: '데이터베이스' },
    { id: 'toeic', name: '토익', date: shiftDate(today, 18), subject: '영어' },
  ]
}

function starterGroups() {
  return {
    subject: ['데이터베이스', '알고리즘', '영어'].map((name) => ({ name, color: '청록' })),
    tag: ['개념', '기출', '실전', '복습'].map((name) => ({ name, color: '' })),
  }
}

function replaceArray(target, items) {
  target.splice(0, target.length, ...items)
}

function replaceObject(target, value) {
  for (const key of Object.keys(target)) delete target[key]
  Object.assign(target, value)
}

export const useJournalStore = defineStore('journal', () => {
  const plans = reactive([])
  const records = reactive([])
  const exams = reactive([])
  const serverExams = useExamStore()
  const groups = reactive({ subject: [], tag: [] })
  const settings = reactive({})
  const storageKey = ref(JOURNAL_STORAGE_KEY)
  const loadedFor = ref(null)
  const focusDay = ref(zonedDateKey(Date.now(), SERVICE_TIME_ZONE))
  const dailyGoals = ref([])
  const dailyGoalStatus = ref('idle')
  const savingDailyGoal = ref(false)
  const todayGoalMinutes = computed(() => goalForDate(focusToday()))
  const examOptions = computed(() => [
    ...serverExams.items,
    ...exams.map((exam) => ({ ...exam, examDate: exam.date })),
  ])
  const upcomingExamOptions = computed(() =>
    examOptions.value.filter((exam) => exam.examDate >= focusToday()),
  )
  let goalRequestVersion = 0
  let nextId = Date.now()

  /** 사용자별 저장소에서 읽고, 처음이면 시안의 예시 기록으로 시작해요. */
  function load(owner = '') {
    syncFocusDay()
    const key = owner ? JOURNAL_STORAGE_KEY + ':' + owner : JOURNAL_STORAGE_KEY
    if (loadedFor.value === key) return
    storageKey.value = key
    loadedFor.value = key
    goalRequestVersion++
    dailyGoals.value = []
    dailyGoalStatus.value = 'idle'
    savingDailyGoal.value = false
    let saved
    try {
      saved = JSON.parse(localStorage.getItem(key))
    } catch {
      // 브라우저 저장소가 막혀 있어도 메모리에서 이어서 써요.
    }
    const today = dateKey()
    replaceArray(plans, saved?.plans ?? starterPlans(today))
    replaceArray(records, saved?.records ?? starterRecords(focusToday()))
    const sample = records.find(
      (record) =>
        record.name === 'DB 기출 풀이' &&
        record.subject === '데이터베이스' &&
        record.exam === 'sql' &&
        record.mode === 'camera' &&
        record.duration === 38 * MINUTE &&
        !record.events,
    )
    if (sample && !Object.hasOwn(sample, 'timelapse')) sample.timelapse = SAMPLE_TIMELAPSE
    replaceArray(exams, saved?.exams ?? starterExams(today))
    replaceObject(groups, saved?.groups ?? starterGroups())
    const savedSettings = saved?.settings ?? {}
    const { environment, trainingSetup } = savedSettings
    replaceObject(settings, { environment, trainingSetup })
    const legacySettings = Object.keys(savedSettings).some(
      (key) => key !== 'environment' && key !== 'trainingSetup',
    )
    if (!saved?.exams || legacySettings) save()
  }

  function save() {
    try {
      localStorage.setItem(
        storageKey.value,
        JSON.stringify({ plans, records, exams, groups, settings }),
      )
      return true
    } catch {
      return false
    }
  }

  /* ---------- 날짜 ---------- */

  function recordDate(record) {
    return zonedDateKey(record.startedAt, SERVICE_TIME_ZONE)
  }

  function syncFocusDay() {
    focusDay.value = zonedDateKey(Date.now(), SERVICE_TIME_ZONE)
  }

  function focusToday() {
    return focusDay.value
  }

  function totalDuration(entries) {
    return entries.reduce((sum, entry) => sum + entry.duration, 0)
  }

  function weekRecords(today = focusToday()) {
    const start = startOfWeek(today)
    const last = shiftDate(start, 6)
    return records.filter((record) => recordDate(record) >= start && recordDate(record) <= last)
  }

  function timeBuckets(entries = weekRecords()) {
    const hourFormat = new Intl.DateTimeFormat('en-GB', {
      timeZone: SERVICE_TIME_ZONE,
      hour: 'numeric',
      hourCycle: 'h23',
    })
    return [
      ['오전 06–12시', 6, 12],
      ['오후 12–18시', 12, 18],
      ['저녁 18–24시', 18, 24],
      ['심야 00–06시', 0, 6],
    ].map(([label, from, to]) => [
      label,
      totalDuration(
        entries.filter((record) => {
          const hour = Number(hourFormat.format(record.startedAt))
          return hour >= from && hour < to
        }),
      ),
    ])
  }

  /* ---------- 계획 ---------- */

  function dayPlans(date) {
    return plans.filter((plan) => plan.date === date).sort((a, b) => a.time.localeCompare(b.time))
  }

  function getPlan(id) {
    return id ? plans.find((plan) => plan.id === id) : undefined
  }

  function planFocusDuration(id) {
    return totalDuration(records.filter((record) => record.planId === id))
  }

  function planEnd(plan) {
    return plan.end || formatTime(timeMinutes(plan.time) + plan.minutes)
  }

  function planStatus(plan, activePlanId) {
    if (activePlanId && plan.id === activePlanId) return '수련 중'
    if (plan.completed) return '완료'
    const now = new Date()
    const time = now.getHours() * 60 + now.getMinutes()
    if (
      plan.date === dateKey(now) &&
      timeMinutes(plan.time) <= time &&
      time < endMinutes(planEnd(plan))
    ) {
      return '현재 일정'
    }
    return '예정'
  }

  function examName(id, savedName) {
    if (id) return examOptions.value.find((exam) => exam.id === id)?.name ?? savedName
  }

  /**
   * 계획·수련록에 연결된 시험 이름 갱신
   * 1. 표시 가능한 시험의 바뀐 이름만 반영
   * 2. 저장이 필요한지 반환
   */
  function updateLinkedExamNames(entries, names) {
    let changed = false
    for (const entry of entries) {
      const name = names.get(entry.exam)
      if (name && entry.examName !== name) {
        entry.examName = name
        changed = true
      }
    }
    return changed
  }

  /**
   * 표시 가능한 서버 시험의 최신 이름을 기존 계획·수련록에 보관
   * 1. 최신 브라우저 저장본에서 이름 필드만 갱신해 다른 탭의 저장 내용을 보존
   * 2. 목록에서 빠진 시험은 보관한 이름 유지
   */
  watch(
    () => serverExams.items,
    (items) => {
      if (!loadedFor.value || !items.length) return
      const names = new Map(items.map(({ id, name }) => [id, name]))
      updateLinkedExamNames([...plans, ...records], names)
      try {
        const saved = JSON.parse(localStorage.getItem(storageKey.value))
        if (
          saved &&
          updateLinkedExamNames([...(saved.plans ?? []), ...(saved.records ?? [])], names)
        ) {
          localStorage.setItem(storageKey.value, JSON.stringify(saved))
        }
      } catch {
        return
      }
    },
    { flush: 'sync' },
  )

  function registerGroups(entry) {
    for (const key of ['subject', 'tag']) {
      const name = entry[key]
      if (name && !groups[key].some((item) => item.name === name)) {
        groups[key].push({ name, color: key === 'subject' ? '청록' : '' })
      }
    }
  }

  function findFreeTime(entries, from, minutes) {
    let free = from
    for (const entry of entries) {
      const busy = timeMinutes(entry.time)
      if (free + minutes <= busy) return free
      free = Math.max(free, endMinutes(planEnd(entry)))
    }
    return free + minutes <= 1440 ? free : null
  }

  /**
   * 일정 저장에 필요한 이름, 기간, 겹침 검사
   * 1. 이름 확인 후 수정 대상 외의 일정과 비교
   * 2. 시간이 겹치면 비어 있는 시작 시각을 포함해 반환
   */
  function validatePlan(data, id = '') {
    if (!data.name.trim()) return { ok: false, nameError: '할 일을 적어 주세요.' }
    const others = dayPlans(data.date).filter((entry) => entry.id !== id)
    const start = timeMinutes(data.time)
    const end = endMinutes(data.end)
    const length = end - start
    const overlaps = others.find(
      (entry) => start < endMinutes(planEnd(entry)) && end > timeMinutes(entry.time),
    )
    if (overlaps || length <= 0 || Number(data.minutes) > length) {
      const invalidLength = length <= 0 || Number(data.minutes) > length
      const free = invalidLength
        ? null
        : (findFreeTime(others, start, length) ?? findFreeTime(others, 0, length))
      const message =
        length <= 0
          ? '종료 시각은 시작보다 뒤로 잡아 주세요.'
          : invalidLength
            ? '목표 순공은 일정 시간 안에서 정해 주세요.'
            : '‘' +
              overlaps.name +
              '’ (' +
              overlaps.time +
              '–' +
              planEnd(overlaps) +
              ')과 시간이 겹쳐요.'
      return {
        ok: false,
        conflict: { message, suggestion: free === null ? null : formatTime(free) },
      }
    }
    return { ok: true }
  }

  /**
   * 계획 저장
   * 1. 이름과 일정 검증 후 과목 ID와 변경 사항 적용
   * 2. 브라우저 저장 실패 시 이전 일정과 선택지 복원
   */
  function submitPlan(data, id = '') {
    const validation = validatePlan(data, id)
    if (!validation.ok) return validation

    const existing = getPlan(id)
    const plan = {
      ...existing,
      ...(Object.hasOwn(data, 'subjectId') ? { subjectId: data.subjectId } : {}),
      id: existing?.id ?? 'plan-' + ++nextId,
      name: data.name.trim(),
      subject: (data.subject ?? '').trim(),
      date: data.date,
      time: data.time,
      end: data.end,
      minutes: Number(data.minutes),
      exam: data.exam ?? '',
      examName: examName(data.exam, existing?.exam === data.exam ? existing?.examName : undefined),
      completed: existing?.completed ?? false,
    }
    const index = plans.findIndex((entry) => entry.id === plan.id)
    const previous = plans[index]
    const subjectCount = groups.subject.length
    const tagCount = groups.tag.length
    if (index < 0) plans.push(plan)
    else plans[index] = plan
    registerGroups(plan)
    if (!save()) {
      if (index < 0) plans.pop()
      else plans[index] = previous
      groups.subject.length = subjectCount
      groups.tag.length = tagCount
      return {
        ok: false,
        conflict: { message: '계획을 저장하지 못했어요. 다시 시도해 주세요.', suggestion: null },
      }
    }
    return { ok: true, plan }
  }

  function removePlan(id) {
    const index = plans.findIndex((plan) => plan.id === id)
    if (index < 0) return false
    const [plan] = plans.splice(index, 1)
    if (!save()) {
      plans.splice(index, 0, plan)
      return false
    }
    return true
  }

  function completePlan(id) {
    const plan = getPlan(id)
    if (!plan) return
    plan.completed = true
    save()
  }

  function nextPlan(id) {
    const plan = getPlan(id)
    const date = plan?.date || dateKey()
    const now = new Date()
    return dayPlans(date).find(
      (entry) =>
        !entry.completed &&
        (plan
          ? entry.time > plan.time
          : timeMinutes(entry.time) > now.getHours() * 60 + now.getMinutes()),
    )
  }

  /* ---------- 기록 ---------- */

  function hasTimelapse(record) {
    return record?.timelapse === SAMPLE_TIMELAPSE
  }

  function removeRecordVideo(index) {
    const record = records[index]
    if (!hasTimelapse(record)) return false
    const previous = record.timelapse
    record.timelapse = null
    if (save()) return true
    record.timelapse = previous
    return false
  }

  /** 1초보다 짧은 수련은 남기지 않아요. 이미 들어 있는 기록이면 다시 저장만 해요. */
  function addRecord(record) {
    if (record.status === 'DISCARDED' || (record.duration < 1000 && record.status !== 'ENDED')) {
      return true
    }
    if (
      records.includes(record) ||
      (record.sessionId && records.some((entry) => entry.sessionId === record.sessionId))
    ) {
      return save()
    }
    if (record.exam) record.examName = examName(record.exam, record.examName)
    records.push(record)
    if (!save()) {
      records.pop()
      return false
    }
    return true
  }

  /**
   * 수련 기록의 이름·과목·태그·시험을 고쳐요.
   * @returns {{ ok: true } | { ok: false, nameError?: string, error?: string }}
   */
  function updateRecord(index, data) {
    const record = records[index]
    if (!record) return { ok: false, error: '수련 기록을 찾을 수 없어요.' }
    const changes = Object.fromEntries(
      ['name', 'subject', 'tag', 'exam'].map((key) => [key, String(data[key] ?? '').trim()]),
    )
    if (!changes.name) return { ok: false, nameError: '수련 이름을 적어 주세요.' }
    changes.examName = examName(
      changes.exam,
      changes.exam === record.exam ? record.examName : undefined,
    )
    if (Object.hasOwn(data, 'subjectId')) changes.subjectId = data.subjectId
    const previous = { ...record }
    const subjectCount = groups.subject.length
    const tagCount = groups.tag.length
    Object.assign(record, changes)
    registerGroups(record)
    if (!save()) {
      Object.assign(record, previous)
      if (!Object.hasOwn(previous, 'subjectId')) delete record.subjectId
      if (!Object.hasOwn(previous, 'examName')) delete record.examName
      groups.subject.length = subjectCount
      groups.tag.length = tagCount
      return { ok: false, error: '변경 내용을 저장하지 못했어요. 다시 시도해 주세요.' }
    }
    return { ok: true }
  }

  /* ---------- 과목 ---------- */

  /**
   * 서버 과목의 변경을 현재 기기의 연결에 반영
   * 1. 과목 ID를 가진 계획, 기록, 최근 수련 설정의 표시 갱신
   * 2. 변경이 있으면 브라우저에 저장
   */
  function syncSubjectLinks(lookup, findId) {
    let changed = false
    for (const entry of [...plans, ...records, ...Object.values(settings.trainingSetup ?? {})]) {
      if (reconcileSubjectLink(entry, lookup, findId)) changed = true
    }
    if (changed) save()
  }

  /* ---------- 하루 순공 목표 ---------- */

  /**
   * 서버의 적용 시작일 순으로 목표 이력 조회
   * 1. 요청을 시작한 상태의 버전 보관
   * 2. 사용자 변경 또는 새 조회 이후 도착한 응답 무시
   * 3. 성공 시 이력 교체, 실패 시 설정에서 재시도 가능 상태 표시
   */
  async function refreshDailyGoals() {
    const version = ++goalRequestVersion
    dailyGoalStatus.value = 'loading'
    try {
      const goals = await getDailyGoals()
      if (version !== goalRequestVersion) return
      dailyGoals.value = goals
      dailyGoalStatus.value = 'ready'
    } catch {
      if (version === goalRequestVersion) dailyGoalStatus.value = 'error'
    }
  }

  /**
   * 오늘 목표 저장
   * 1. 요청 도중 중복 저장 잠금
   * 2. 서버가 반환한 적용일의 행을 교체하고 날짜순 유지
   * 3. 변경된 계정의 목표 이력 보호
   */
  async function saveTodayGoal(goalMinutes) {
    if (savingDailyGoal.value) return
    const owner = loadedFor.value
    savingDailyGoal.value = true
    try {
      const saved = await putTodayDailyGoal(goalMinutes)
      if (loadedFor.value !== owner) return
      const otherDays = dailyGoals.value.filter(
        (goal) => goal.effectiveFrom !== saved.effectiveFrom,
      )
      dailyGoals.value = [...otherDays, saved].sort((a, b) =>
        a.effectiveFrom.localeCompare(b.effectiveFrom),
      )
      syncFocusDay()
    } finally {
      if (loadedFor.value === owner) savingDailyGoal.value = false
    }
  }

  /**
   * 날짜에 적용되는 하루 목표 조회
   * 1. 해당 날짜까지의 이력 중 가장 최근 행의 목표 반환
   * 2. 오늘 적용될 이력이 없는 계정은 조회 성공 후 기본 120분 표시
   * 3. 목표 적용 전 날짜나 첫 조회 실패 시 null 반환
   */
  function goalForDate(day) {
    const goal = dailyGoals.value.findLast(({ effectiveFrom }) => effectiveFrom <= day)
    if (goal) return goal.goalMinutes
    if (day === focusToday() && dailyGoalStatus.value === 'ready') return DEFAULT_DAILY_GOAL_MINUTES
    return null
  }

  /* ---------- 수련 현황 ---------- */

  /**
   * 오른쪽 위 두루마리의 수련 현황이에요. 진행 중인 수련의 순공은 오늘과 이번 주에 한 번씩 더해요.
   * @param {object|null} session 진행 중인 수련
   * @param {number} activeElapsed 진행 중인 수련의 순공(밀리초)
   */
  function overview(session = null, activeElapsed = 0) {
    const today = focusToday()
    const dailyDurations = new Map()
    for (const record of records) {
      const day = recordDate(record)
      dailyDurations.set(day, (dailyDurations.get(day) ?? 0) + record.duration)
    }
    const saved = dailyDurations.get(today) ?? 0
    const activeDate = session ? recordDate(session) : ''
    const active = session ? Math.min(activeElapsed, session.target ?? Infinity) : 0
    const duration = saved + (activeDate === today ? active : 0)
    const goalMinutes = todayGoalMinutes.value
    const goal = goalMinutes === null ? null : goalMinutes * MINUTE
    let remaining =
      dailyGoalStatus.value === 'error' ? '목표를 불러오지 못했어요.' : '목표 불러오는 중…'
    if (goal !== null) {
      const minutes = Math.ceil((goal - duration) / MINUTE)
      remaining = minutes > 0 ? '목표까지 ' + formatDuration(minutes * MINUTE) : '오늘 목표 달성'
    }
    const goalLabel = goal === null ? '' : '오늘 목표 ' + formatDuration(goal)

    const weekStart = startOfWeek(today)
    const weekEnd = shiftDate(weekStart, 6)
    const weeklyDuration =
      totalDuration(weekRecords(today)) +
      (activeDate >= weekStart && activeDate <= weekEnd ? active : 0)
    const reachedGoal = (day) => {
      const minutes = goalForDate(day)
      return minutes !== null && (dailyDurations.get(day) ?? 0) >= minutes * MINUTE
    }
    let streak = 0
    let day = reachedGoal(today) ? today : shiftDate(today, -1)
    while (reachedGoal(day)) {
      streak++
      day = shiftDate(day, -1)
    }
    const plansToday = dayPlans(dateKey())
    const completed = plansToday.filter((plan) => plan.completed).length
    return {
      duration,
      goal,
      remaining,
      goalLabel,
      totals: [
        ['이번 주 누적', formatDuration(weeklyDuration)],
        ['연속 수련', streak + '일'],
        ['오늘 계획', completed + '/' + plansToday.length + ' 완료'],
      ],
    }
  }

  return {
    plans,
    records,
    exams,
    examOptions,
    upcomingExamOptions,
    groups,
    settings,
    dailyGoalStatus,
    savingDailyGoal,
    todayGoalMinutes,
    load,
    save,
    recordDate,
    syncFocusDay,
    focusToday,
    totalDuration,
    weekRecords,
    timeBuckets,
    dayPlans,
    planFocusDuration,
    getPlan,
    planEnd,
    planStatus,
    examName,
    findFreeTime,
    validatePlan,
    submitPlan,
    removePlan,
    completePlan,
    nextPlan,
    hasTimelapse,
    removeRecordVideo,
    addRecord,
    updateRecord,
    syncSubjectLinks,
    refreshDailyGoals,
    saveTodayGoal,
    goalForDate,
    overview,
  }
})
