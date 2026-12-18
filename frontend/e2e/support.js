import { expect } from '@playwright/test'
import { mockPlanApi } from './plan-fixtures.js'
import { mockRecordApi } from './record-fixtures.js'
import { mockStatisticsApi } from './statistics-fixtures.js'

// 시안 캡처를 찍은 날(2026-12-02 수요일)의 오후 1시로 시계를 맞춰요.
export const NOW = new Date('2026-12-02T13:00:00+09:00')
export const USER = { id: 41, nickname: '청연', providers: ['GOOGLE'] }

// 가입 약관 목록 응답 (본문은 짧게)
export const TERMS = [
  {
    type: 'SERVICE',
    title: '서비스 이용약관',
    required: true,
    version: '2026-12-07',
    content: '# 제1조 (목적)\n이 약관은 서비스 이용 조건을 정합니다.',
  },
  {
    type: 'PRIVACY',
    title: '개인정보 수집·이용',
    required: true,
    version: '2026-12-07',
    summary: '탈퇴 30일 뒤 파기해요.',
    content: '# 1. 수집 항목\n- 소셜 계정 식별값\n- 무호',
  },
  {
    type: 'AGE_14',
    title: '만 14세 이상 확인',
    required: true,
    version: '2026-12-07',
    summary: '만 14세 미만은 가입할 수 없어요.',
    content: '본인은 만 14세 이상입니다.',
  },
  {
    type: 'MARKETING',
    title: '마케팅 정보 수신',
    required: false,
    version: '2026-12-07',
    summary: '설정에서 언제든 끌 수 있어요.',
    content: '이메일로 소식을 보냅니다.',
  },
]

const QUALIFICATION_NAMES = ['정보처리기사', '정보보안기사', '전기기사', '산업안전기사']

// 국가기술자격 정기 기사 시험 회차 예시 (공공데이터 응답을 서버가 정리한 형태)
function examSchedules(name, year) {
  const rounds = [
    ['01-12', '01-15', '02-13', '03-05', '03-12', '03-22', '03-25', '04-17', '05-07', '06-11'],
    ['04-13', '04-16', '05-08', '05-28', '06-11', '06-21', '06-24', '07-17', '08-06', '09-10'],
    ['06-15', '06-18', '07-10', '07-30', '08-13', '08-23', '08-26', '09-18', '10-08', '11-12'],
  ]
  return rounds.map((days, index) => {
    const [a, b, c, d, e, f, g, h, i, j] = days.map((day) => `${year}-${day}`)
    return {
      id: `${name}-${year}-${index + 1}`,
      qualificationName: name,
      round: `${year}년 정기 기사 ${index + 1}회`,
      written: { registerStart: a, registerEnd: b, examStart: c, examEnd: d, passDate: e },
      practical: { registerStart: f, registerEnd: g, examStart: h, examEnd: i, passDate: j },
    }
  })
}

function ok(data) {
  return { json: { success: true, data, error: null } }
}

function fail(status, code, message, details) {
  return { status, json: { success: false, data: null, error: { code, message, details } } }
}

/**
 * 백엔드 인증 API(docs/backend/01-auth.md)를 흉내 내요.
 * @returns 호출 기록과 상태를 바꾸는 손잡이
 */
export async function mockApi(
  page,
  {
    loggedIn = true,
    user = USER,
    callback = 'LOGGED_IN',
    time = NOW,
    exams = [],
    subjects = [],
  } = {},
) {
  const effectiveFrom = new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'Asia/Seoul',
    dateStyle: 'short',
  }).format(time)
  const marketingTerms = TERMS.find(({ type }) => type === 'MARKETING')
  const state = {
    loggedIn,
    user,
    callback,
    calls: [],
    subjects: subjects.map((subject) => ({ ...subject })),
    exams,
    activeSession: null,
    autoEndedSession: null,
    marketingConsent: {
      agreed: false,
      version: marketingTerms.version,
      summary: marketingTerms.summary,
    },
    dailyGoals: [{ effectiveFrom: '2026-11-01', goalMinutes: 120 }],
  }
  await page.route(/\/api\/rooms(?:\?|$)/, (route) =>
    route.fulfill(ok({ rooms: [], totalCount: 0 })),
  )
  state.growth = { innerPower: 680, todayPower: 0, version: 0, realm: 'SAMRYU' }
  await page.route('**/api/growth', (route) => route.fulfill(ok(state.growth)))
  state.quests = {
    serverTime: '2026-12-02T14:59:00Z',
    daily: questPage('DAILY', 4),
    weekly: questPage('WEEKLY', 15),
  }
  await page.route('**/api/quests/*/claim', (route) => {
    const fields = route.request().postDataJSON()
    state.calls.push({ type: 'claim', fields })
    const quest = state.quests[fields.periodType.toLowerCase()].quests[0]
    quest.status = 'CLAIMED'
    state.growth.innerPower += quest.reward
    state.growth.todayPower += quest.reward
    state.growth.version++
    return route.fulfill(
      ok({ granted: true, reward: quest.reward, promotion: state.promotion, growth: state.growth }),
    )
  })
  await page.route('**/api/quests', (route) => {
    state.calls.push({ type: 'quests' })
    return route.fulfill(ok(state.quests))
  })
  await page.route('**/api/auth/me', (route) =>
    route.fulfill(
      state.loggedIn ? ok(state.user) : fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'),
    ),
  )
  await page.route('**/api/auth/logout', (route) => {
    state.calls.push({ type: 'logout' })
    state.loggedIn = false
    return route.fulfill({ status: 204, body: '' })
  })
  let nextSubjectId = 1
  function addSubject(name, colorKey) {
    const item = {
      id: `subject-${nextSubjectId++}`,
      name,
      colorKey,
      sortOrder: state.subjects.length,
    }
    state.subjects.push(item)
    return item
  }
  await page.route(/\/api\/subjects(?:\?|$)/, (route) => {
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    if (route.request().method() === 'GET') {
      const query = new URL(route.request().url()).searchParams.get('q')?.trim() ?? ''
      return route.fulfill(ok(state.subjects.filter(({ name }) => name.includes(query))))
    }
    const { name, colorKey } = route.request().postDataJSON()
    if (state.subjects.some((item) => item.name === name)) {
      return route.fulfill(fail(409, 'SUBJECT_NAME_TAKEN', '같은 이름의 과목이 있어요.'))
    }
    return route.fulfill({ status: 201, ...ok(addSubject(name, colorKey)) })
  })
  await page.route('**/api/subjects/*', (route) => {
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    const id = new URL(route.request().url()).pathname.split('/').at(-1)
    const index = state.subjects.findIndex((item) => item.id === id)
    if (index === -1) return route.fulfill(fail(404, 'SUBJECT_NOT_FOUND', '과목을 찾을 수 없어요.'))
    if (route.request().method() === 'DELETE') {
      state.subjects.splice(index, 1)
      return route.fulfill({ status: 204, body: '' })
    }
    const { name, colorKey, position } = route.request().postDataJSON()
    if (state.subjects.some((item) => item.id !== id && item.name === name)) {
      return route.fulfill(fail(409, 'SUBJECT_NAME_TAKEN', '같은 이름의 과목이 있어요.'))
    }
    const [item] = state.subjects.splice(index, 1)
    Object.assign(item, { name, colorKey })
    state.subjects.splice(position - 1, 0, item)
    state.subjects.forEach((subject, index) => (subject.sortOrder = index))
    return route.fulfill(ok(item))
  })
  await page.route('**/api/subjects/resolve', (route) => {
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    const name = route.request().postDataJSON().name.trim()
    const item = state.subjects.find((subject) => subject.name === name) ?? addSubject(name, 'PINE')
    state.calls.push({ type: 'resolve-subject', name, id: item.id })
    return route.fulfill(ok(item))
  })
  let nextExamId = 1
  await page.route('**/api/exams', (route) => {
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    if (route.request().method() === 'GET') return route.fulfill(ok(state.exams))
    const exam = { id: `exam-${nextExamId++}`, ...route.request().postDataJSON() }
    state.exams.push(exam)
    return route.fulfill({ status: 201, ...ok(exam) })
  })
  await page.route('**/api/exams/*', (route) => {
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    const id = new URL(route.request().url()).pathname.split('/').at(-1)
    const index = state.exams.findIndex((exam) => exam.id === id)
    if (index === -1) return route.fulfill(fail(404, 'EXAM_NOT_FOUND', '시험을 찾을 수 없어요.'))
    if (route.request().method() === 'DELETE') {
      state.exams.splice(index, 1)
      return route.fulfill({ status: 204, body: '' })
    }
    state.exams[index] = { id, ...route.request().postDataJSON() }
    for (const plan of [...state.plans, ...state.records]) {
      if (plan.examId === id) plan.examName = state.exams[index].name
    }
    return route.fulfill(ok(state.exams[index]))
  })
  await page.route('**/api/qualifications/exam-schedules**', (route) => {
    const params = new URL(route.request().url()).searchParams
    const keyword = params.get('keyword') ?? ''
    const year = params.get('year') ?? '2027'
    state.calls.push({ type: 'exam-schedules', keyword, year })
    return route.fulfill(
      ok(QUALIFICATION_NAMES.includes(keyword) ? examSchedules(keyword, year) : []),
    )
  })
  await mockPlanApi(page, state, effectiveFrom, addSubject)
  await mockRecordApi(page, state)
  const sessions = new Map()
  const sessionEvents = new Map()
  const endedSessions = new Map()
  const setups = new Map()
  let setupVersion = 0
  await page.route('**/api/users/me/training-setup/*', (route) => {
    const kind = new URL(route.request().url()).pathname.split('/').at(-1)
    if (route.request().method() === 'PUT') {
      const { version, ...setup } = route.request().postDataJSON()
      if (version !== setupVersion) return route.fulfill(fail(409, 'CONCURRENT_MODIFICATION'))
      setups.set(kind, setup)
      setupVersion++
    }
    const setup = setups.get(kind) ?? null
    const subjectName = state.subjects.find(({ id }) => id === setup?.subjectId)?.name ?? null
    return route.fulfill(ok({ version: setupVersion, setup, subjectName }))
  })
  await page.route(/\/api\/sessions\/active\?/, (route) => {
    const device = new URL(route.request().url()).searchParams.get('clientDeviceId')
    const active = state.activeSession
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    if (!active) return route.fulfill(ok(null))
    if (active.clientDeviceId !== device) {
      return route.fulfill(
        fail(409, 'SESSION_ON_OTHER_DEVICE', '다른 기기에서 수련 중이에요.', {
          sessionId: active.id,
        }),
      )
    }
    return route.fulfill(ok(active))
  })
  await page.route('**/api/sessions/*/events', (route) => {
    const body = route.request().postDataJSON()
    state.calls.push({ type: 'session-events', body })
    const sessionId = new URL(route.request().url()).pathname.split('/').at(-2)
    const recorded = sessionEvents.get(sessionId) ?? new Map()
    for (const event of body.events) recorded.set(event.eventId, event)
    sessionEvents.set(sessionId, recorded)
    if (state.activeSession?.id === sessionId) {
      state.activeSession.lastSeenAt =
        body.events.at(-1)?.occurredAt ?? state.activeSession.lastSeenAt
    }
    return route.fulfill(ok({ currentState: 'FOCUS' }))
  })
  await page.route('**/api/sessions/*/end', (route) => {
    const sessionId = new URL(route.request().url()).pathname.split('/').at(-2)
    const { clientDeviceId, endedAt } = route.request().postDataJSON()
    state.calls.push({ type: 'end-session', sessionId, clientDeviceId, endedAt })
    const existing = endedSessions.get(sessionId)
    const sessionDevice = (existing ?? state.activeSession)?.clientDeviceId
    if (sessionDevice && clientDeviceId !== sessionDevice) {
      return route.fulfill(fail(409, 'SESSION_ON_OTHER_DEVICE', '다른 기기에서 수련 중이에요.'))
    }
    if (existing) return route.fulfill(ok(existing.result))
    const session = state.activeSession
    if (session?.id !== sessionId) {
      return route.fulfill(fail(404, 'SESSION_NOT_FOUND', '수련을 찾을 수 없어요.'))
    }

    const discarded = Date.parse(endedAt) - Date.parse(session.startedAt) < 1000
    let focusSeconds = 0
    let cursor = Math.floor(Date.parse(session.startedAt) / 1000)
    let focused = true
    const events = sessionEvents.get(sessionId)?.values() ?? []
    for (const event of events) {
      if (event.type !== 'PAUSE' && event.type !== 'FOCUS') continue
      const time = Math.floor(Date.parse(event.occurredAt) / 1000)
      if (focused) focusSeconds += time - cursor
      focused = event.type === 'FOCUS'
      cursor = time
    }
    if (focused) focusSeconds += Math.floor(Date.parse(endedAt) / 1000) - cursor
    const result = {
      id: sessionId,
      status: discarded ? 'DISCARDED' : 'ENDED',
      startedAt: session.startedAt,
      endedAt,
      endReason: 'USER',
      focusSeconds: discarded ? 0 : focusSeconds,
    }
    endedSessions.set(sessionId, { clientDeviceId, result })
    if (!discarded) state.records.push({ ...session, ...result })
    state.activeSession = null
    return route.fulfill(ok(result))
  })
  await page.route('**/api/sessions/*/end-from-other-device', (route) => {
    const id = new URL(route.request().url()).pathname.split('/').at(-2)
    state.calls.push({ type: 'end-from-other-device', id })
    if (state.activeSession?.id !== id) {
      return route.fulfill(fail(404, 'SESSION_NOT_FOUND', '수련을 찾을 수 없어요.'))
    }
    state.activeSession = null
    return route.fulfill(ok({ id, status: 'ENDED', endReason: 'USER', focusSeconds: 180 }))
  })
  await page.route('**/api/sessions/*/recovery-result', (route) => {
    const sessionId = new URL(route.request().url()).pathname.split('/').at(-2)
    if (state.autoEndedSession?.id === sessionId) {
      return route.fulfill(ok(state.autoEndedSession))
    }
    return route.fulfill(fail(404, 'SESSION_NOT_FOUND', '수련을 찾을 수 없어요.'))
  })
  await page.route('**/api/sessions', (route) => {
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    const body = route.request().postDataJSON()
    state.calls.push({ type: 'start-session', body })
    const existing = sessions.get(body.clientKey)
    if (existing) return route.fulfill(ok(existing))
    if (state.activeSession) {
      return route.fulfill(fail(409, 'SESSION_ALREADY_ACTIVE', '이미 진행 중인 수련이 있어요.'))
    }
    const {
      clientDeviceId,
      kind,
      placeCode,
      planId,
      startedAt,
      targetSeconds,
      title,
      subjectId,
      examId,
    } = body
    const session = {
      id: body.clientKey,
      roundNo: sessions.size + 1,
      status: 'ACTIVE',
      clientDeviceId,
      lastSeenAt: startedAt,
      kind,
      placeCode,
      planId,
      subjectId,
      examId,
      startedAt,
      targetSeconds,
      title,
    }
    sessions.set(body.clientKey, session)
    state.activeSession = session
    return route.fulfill({ status: 201, ...ok(session) })
  })
  await mockStatisticsApi(page, state, effectiveFrom)
  await page.route('**/api/users/me/daily-goals', (route) => route.fulfill(ok(state.dailyGoals)))
  await page.route('**/api/users/me/daily-goals/today', (route) => {
    const { goalMinutes } = route.request().postDataJSON()
    const saved = { effectiveFrom, goalMinutes }
    state.calls.push({ type: 'daily-goal', goalMinutes })
    state.dailyGoals = [
      ...state.dailyGoals.filter((goal) => goal.effectiveFrom !== effectiveFrom),
      saved,
    ]
    return route.fulfill(ok(saved))
  })
  await page.route('**/api/users/me/marketing-consent', (route) => {
    if (!state.loggedIn) {
      return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    }
    if (route.request().method() === 'PUT') {
      const body = route.request().postDataJSON()
      state.calls.push({ type: 'marketing-consent', body })
      state.marketingConsent = { ...state.marketingConsent, agreed: body.agreed }
    }
    return route.fulfill(ok(state.marketingConsent))
  })
  await page.route('**/api/auth/oauth/*/authorize-url', (route) => {
    const url = new URL(route.request().url())
    const provider = url.pathname.split('/').at(-2)
    state.calls.push({ type: 'authorize', provider })
    return route.fulfill(
      ok({ url: `${url.origin}/auth/callback/${provider}?code=test-code&state=test-state` }),
    )
  })
  await page.route('**/api/auth/oauth/*/callback', (route) => {
    const provider = new URL(route.request().url()).pathname.split('/').at(-2)
    state.calls.push({ type: 'callback', provider, body: route.request().postDataJSON() })
    if (state.callback === 'SIGNUP_REQUIRED') {
      return route.fulfill(ok({ status: 'SIGNUP_REQUIRED', suggestedNickname: '매화검수' }))
    }
    state.loggedIn = true
    return route.fulfill(ok({ status: 'LOGGED_IN', user: state.user }))
  })
  // 약관 조회·동의 (가입 1단계)
  await page.route('**/api/terms', (route) => route.fulfill(ok(TERMS)))
  await page.route('**/api/terms/privacy-policy', (route) =>
    route.fulfill(
      ok({
        title: '개인정보 처리방침',
        version: '2026-12-07',
        content: '# 1. 개인정보의 처리 목적\n- 회원 관리',
      }),
    ),
  )
  await page.route('**/api/auth/signup/terms', (route) => {
    state.calls.push({ type: 'terms', body: route.request().postDataJSON() })
    return route.fulfill({ status: 204, body: '' })
  })
  await page.route('**/api/auth/signup/nickname-check', (route) => {
    const { nickname } = route.request().postDataJSON()
    return route.fulfill(ok({ available: nickname !== state.user.nickname }))
  })
  await page.route('**/api/auth/signup', (route) => {
    const body = route.request().postDataJSON()
    state.calls.push({ type: 'signup', body })
    state.user = { ...state.user, nickname: body.nickname, sect: body.sect }
    state.loggedIn = true
    return route.fulfill(ok(state.user))
  })
  return state
}

/**
 * 고정한 시계와 로그인 상태로 연무장에 들어가요.
 * paused면 시계를 멈춰 두고 clock.fastForward로만 시간을 보내요. (수련 시간을 정확히 재려고)
 */
export async function enterYard(page, { time = NOW, paused = false, ...options } = {}) {
  if (paused) {
    // 가상 시계를 수십 분 이동하는 테스트에는 종료되지 않는 브라우저 영상 트랙을 사용한다.
    await page.addInitScript(() => {
      const camera = { kind: 'videoinput', deviceId: 'test-camera', label: '테스트 카메라' }
      if (!navigator.mediaDevices) return
      const canvases = new Set()
      navigator.mediaDevices.getUserMedia = async () => {
        const canvas = document.createElement('canvas')
        canvas.width = 32
        canvas.height = 32
        canvas.getContext('2d').fillRect(0, 0, 32, 32)
        const stream = canvas.captureStream(1)
        canvases.add(canvas)
        const track = stream.getVideoTracks()[0]
        const stop = track.stop.bind(track)
        track.stop = () => {
          canvases.delete(canvas)
          stop()
        }
        track.getSettings = () => ({ deviceId: camera.deviceId })
        return stream
      }
      navigator.mediaDevices.enumerateDevices = async () => [camera]
    })
    await page.clock.install({ time: new Date(time.getTime() - 60_000) })
    await page.clock.pauseAt(time)
  } else {
    await page.clock.install({ time })
  }
  const api = await mockApi(page, { ...options, time })
  await page.goto('/')
  await expect(page.locator('main.yard')).toBeVisible()
  return api
}

// 실제 모바일 진입점에서 이동한다. 부속 기능은 상위 화면을 먼저 연다.
export async function openFromNav(page, label) {
  const entry =
    {
      '수련 일정': '일정',
      '과목 관리': '일정',
      수련록: '기록',
      '기록 찾기': '기록',
      '순공 통계': '통계',
      문파: '합동 수련방',
    }[label] ?? label
  await page.getByRole('button', { name: entry, exact: true }).click()
  await expect(panel(page)).toBeVisible()
  if (['과목 관리', '기록 찾기'].includes(label))
    await panel(page).getByRole('button', { name: label, exact: true }).click()
}

// 홈 상단 아이콘으로 수련 현황판을 켠다.
export async function showStatusBoard(page) {
  const toggle = page.getByRole('button', { name: '수련 현황', exact: true })
  if ((await toggle.getAttribute('aria-pressed')) !== 'true') await toggle.click()
  await expect(page.locator('#yard-home-board .yard-plan-board')).toBeVisible()
}

// 주간표에서 날짜를 눌러 하루 일정 화면으로 이동한다. 이미 하루 화면이면 주간표로 돌아간 뒤 이동한다.
export async function openScheduleDay(page, date) {
  const dialog = panel(page)
  if (!(await dialog.isVisible())) await openFromNav(page, '수련 일정')
  if ((await dialog.getAttribute('data-panel')) === 'schedule-day') {
    await dialog.getByRole('button', { name: '뒤로 가기' }).click()
  }
  await dialog.locator(`.week-board-day[data-journal-date="${date}"]`).click()
  await expect(dialog).toHaveAttribute('data-panel', 'schedule-day')
}

// 하루 일정 카드 목록
export function dayCards(page) {
  return panel(page).locator('#schedule-day .day-cards')
}

// 하루 일정 화면에서 계획 추가 창을 열고, 시작 시각을 주면 50분 계획으로 채운다.
export async function addPlanOn(page, date, start) {
  await openScheduleDay(page, date)
  await panel(page).getByRole('button', { name: '+ 이 날 계획 추가' }).click()
  const form = page.locator('#schedule-form')
  await expect(form).toBeVisible()
  if (!start) return form
  const [hour, minute] = start.split(':').map(Number)
  const end = hour * 60 + minute + 50
  for (const [label, total] of [
    ['시작 시각', hour * 60 + minute],
    ['종료 시각', end % 1440],
  ]) {
    const h = Math.floor(total / 60)
    await form.getByLabel(`${label} 오전·오후`, { exact: true }).selectOption(h < 12 ? 'am' : 'pm')
    await form
      .getByLabel(`${label} 시`, { exact: true })
      .fill(String(h % 12 || 12).padStart(2, '0'))
    await form.getByLabel(`${label} 분`, { exact: true }).fill(String(total % 60).padStart(2, '0'))
  }
  return form
}

export async function chooseTraining(page, label) {
  await openFromNav(page, '수련')
  await panel(page).getByRole('button', { name: label, exact: true }).click()
}

export function panel(page) {
  return page.locator('#yard-panel')
}

export function panelTitle(page) {
  return page.locator('#panel-title')
}

export async function selectSubject(page, name, form = panel(page)) {
  const search = form.getByRole('combobox', { name: '과목', exact: true })
  await search.fill(name)
  await page.clock.runFor(200)
  const option = form.getByRole('listbox', { name: '등록한 과목' }).getByRole('option', {
    name,
    exact: true,
  })
  const add = form.getByRole('button', { name: '+ 과목 등록' })
  await expect(option.or(add)).toBeVisible()
  if (await option.isVisible()) {
    await option.click()
  } else {
    await add.click()
    await page
      .getByRole('dialog', { name: '과목 등록' })
      .getByRole('button', { name: '등록', exact: true })
      .click()
  }
  await expect(search).toHaveValue(name)
}

/** 수련 준비를 마치고 시작해요. (카메라 켜기 → 장소 → 과목 → 시간) */
export async function startTraining(page, { kind = 'prepare', place, subject, minutes } = {}) {
  const dialog = panel(page)
  await chooseTraining(page, kind === 'prepare' ? '폐관 수련' : '운기 조식')
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '카메라 켜기' }).click()
  await expect(dialog.getByRole('button', { name: '카메라 끄기' })).toBeVisible()
  if (place) await dialog.getByLabel(place).check()
  if (subject) await selectSubject(page, subject, dialog)
  if (minutes) await dialog.locator('#minutes').fill(String(minutes))
  await dialog.getByRole('button', { name: '다음' }).click()
  await expect(dialog.getByRole('heading', { name: '카메라 배치 방법' })).toBeVisible()
  await dialog.getByRole('button', { name: '시작' }).click()
  await expect(dialog).toBeHidden()
  await expect(page.locator('main.yard')).toHaveClass(/focus-mode/)
}

/**
 * 1. 일일·주간 탭 및 수령 검증용 진행 상태 생성
 */
function questPage(periodType, count) {
  const daily = periodType === 'DAILY'
  return {
    periodType,
    catalogVersion: 'v1',
    periodStart: daily ? '2026-12-02' : '2026-11-30',
    expiresAt: daily ? '2026-12-02T15:00:00Z' : '2026-12-06T15:00:00Z',
    candidateCount: daily ? 7 : 40,
    drawCount: count,
    daysLeft: daily ? 1 : 5,
    quests: Array.from({ length: count }, (_, i) => ({
      id: (daily ? 'd-' : 'w-') + i,
      title: i === 0 ? '순공 30분 쌓기' : '수련 ' + (i + 1) + '회 마치기',
      goal: i === 0 ? 30 : i + 1,
      unit: i === 0 ? '분' : '회',
      current: i === 0 ? 30 : 2,
      reward: 20,
      status: i === 0 ? 'CLAIMABLE' : i === 1 ? 'CLAIMED' : 'IN_PROGRESS',
    })),
  }
}

export async function mockExampleRoomDirectory(page) {
  const exampleRooms = [
    ['engineer', '정처기 실기 D-11 합숙', 'CERTIFICATE', 18, 11],
    ['toeic', '새벽 토익 900 문파', 'LANGUAGE', 30, 24],
    ['civil', '공시 합격 기원 화산방', 'CIVIL_SERVICE', 20, 17],
    ['ncs', 'NCS 모듈형 하루 2세트', 'NCS_JOB', 12, 8],
    ['coding', '코테 매일 두 문제', 'CODING', 10, 6],
    ['reading', '아침 독서 한 시간', 'SELF_GROWTH', 15, 4],
  ]
  await page.route(/\/api\/rooms(?:\?|$)/, (route) => {
    const selected = new URL(route.request().url()).searchParams.get('category')
    const rooms = exampleRooms
      .filter(([, , category]) => !selected || category === selected)
      .map(([id, name, category, capacity, memberCount]) => ({
        id,
        name,
        category,
        capacity,
        memberCount,
        description: '',
        goalMinutes: 240,
        studyingCount: 0,
        passwordProtected: id === 'civil' || id === 'ncs',
        member: false,
      }))
    return route.fulfill({ json: { success: true, data: { rooms, totalCount: rooms.length } } })
  })
}
