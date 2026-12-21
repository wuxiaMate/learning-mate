import { mkdirSync, writeFileSync } from 'node:fs'
import { join, relative, sep } from 'node:path'
import { expect, test } from '@playwright/test'
import {
  NOW,
  mockApi,
  mockExampleRoomDirectory,
  addPlanOn,
  chooseTraining,
  openFromNav,
  openScheduleDay,
  panel,
  selectSubject,
  showStatusBoard,
} from './support.js'

/**
 * 와이어프레임 캡처
 * - 실제 Vue 화면을 예시 기록·고정 시계로 390×844 캡처해 webp와 목차(index.html)로 저장
 * - 실행: WIREFRAME_DIR=../Wireframe/v0.6 npx playwright test wireframe
 */
const OUT = process.env.WIREFRAME_DIR
const VERSION = process.env.WIREFRAME_VERSION ?? 'v0.6'

test.skip(!OUT, 'WIREFRAME_DIR가 없으면 와이어프레임 캡처를 건너뛰어요.')
test.use({ viewport: { width: 390, height: 844 }, hasTouch: true })
test.describe.configure({ mode: 'parallel' })

const SOLAR_DAY = new Date('2026-12-07T13:00:00+09:00')
const EXAMS = [
  { id: 'exam-sql', name: '정보처리기사 실기', examDate: '2026-12-13', subjectIds: ['subject-db'] },
  { id: 'exam-toeic', name: '토익', examDate: '2026-12-20', subjectIds: ['subject-en'] },
  { id: 'exam-past', name: 'SQLD', examDate: '2026-11-15', subjectIds: [] },
]
const SUBJECTS = [
  { id: 'subject-db', name: '데이터베이스', colorKey: 'PINE', sortOrder: 0 },
  { id: 'subject-algo', name: '알고리즘', colorKey: 'INK', sortOrder: 1 },
  { id: 'subject-en', name: '영어', colorKey: 'SAND', sortOrder: 2 },
]

const nav = (page, label) => openFromNav(page, label)
const navLink = (page, open) =>
  openFromNav(
    page,
    { together: '문파', ranking: '랭킹', story: '영웅담', settings: '설정', quests: '퀘스트' }[
      open
    ],
  )

async function prepare(page, { kind = 'prepare', camera = true, place, subject } = {}) {
  await chooseTraining(page, kind === 'prepare' ? '폐관 수련' : '운기 조식')
  await page.locator('#yard-panel .prepare-start').click()
  if (camera) {
    await page.locator('#yard-panel [data-setup-camera]').click()
    await expect(page.locator('#yard-panel .prepare-start')).toBeEnabled()
  }
  if (place) await page.locator(`#yard-panel input[value="${place}"]`).check()
  if (subject) await selectSubject(page, subject)
}

async function startWaterfall(page) {
  await prepare(page, { place: 'waterfall', subject: '알고리즘' })
  await page.locator('#yard-panel .prepare-start').click()
  await page.locator('#yard-panel .prepare-start').click()
  await expect(page.locator('main.yard')).toHaveClass(/focus-mode/)
  await page.clock.fastForward('17:24')
  // 시계를 건너뛴 직후 바로 조작하면 가짜 카메라가 끊긴 상태로 찍혀서, 밀린 타이머가 끝나기를 기다려요.
  await page.waitForTimeout(2000)
}

async function startBreathing(page) {
  await prepare(page, { kind: 'breathing', place: 'plum', subject: '자유 수련' })
  await page.locator('#yard-panel .prepare-start').click()
  await page.locator('#yard-panel .prepare-start').click()
  await expect(page.locator('main.yard')).toHaveClass(/focus-mode/)
  await page.clock.fastForward('12:40')
  // 시계를 건너뛴 직후 바로 조작하면 가짜 카메라가 끊긴 상태로 찍혀서, 밀린 타이머가 끝나기를 기다려요.
  await page.waitForTimeout(2000)
}

async function openQualification(page, keyword) {
  await nav(page, '과목 관리')
  await page.locator('#exams-tab').click()
  await page.locator('[data-open="qualification-search"]').click()
  if (keyword) {
    await page
      .getByRole('dialog', { name: '국가자격 시험일정' })
      .getByRole('button', { name: keyword })
      .click()
    await expect(page.locator('.qualification-round').first()).toBeVisible()
  }
}

// 소백 답변은 서버가 안내 목록(backend/sobaek/catalog.json)으로 만들어요. 캡처에서는 같은 안내 문장으로 응답해요.
const SOBAEK_GUIDES = [
  [/절기/, null, '연무장 수련 현황판의 오늘 날짜와 절기 안내를 확인하세요.'],
  [/순위|랭킹/, 'ranking', '화산파 랭킹을 열고 누적 또는 이번 주 탭을 고르세요. 내 순위와 집계 시각을 확인할 수 있어요.'],
  [/경지|성장/, 'growth', '연무장 무인 초상에서 무인 성장을 열고 현재 경지·내공·익힌 동작과 다음 단계 정보를 확인하세요.'],
  [/퀘스트/, 'quests', '퀘스트를 열고 일일·주간 목록에서 남은 조건과 보상을 확인하세요.'],
  [/일정/, 'schedule', '수련 일정을 열고 원하는 주와 날짜를 선택하세요. 해당 날짜의 계획과 수련 상태를 확인할 수 있어요.'],
]

async function mockSobaek(page) {
  await page.route('**/api/sobaek/guide', (route) => {
    const { question } = route.request().postDataJSON()
    const [, panel, text] = SOBAEK_GUIDES.find(([pattern]) => pattern.test(question)) ?? []
    const data = text
      ? { type: 'guide', text, navigation: panel ? { panel, tab: null, directory: false, roomId: null } : null }
      : { type: 'unknown', text: '그 질문은 아직 안내할 수 없어요.', navigation: null }
    return route.fulfill({ json: { success: true, data, error: null } })
  })
}

async function askPet(page, question) {
  await page.locator('[data-spirit-pet]').click()
  if (question) {
    await page.locator('.pet-ask input').fill(question)
    await page.locator('.pet-ask input').press('Enter')
  }
}

async function agentTo(page, step) {
  await nav(page, '수련 일정')
  await page.locator('[data-open="study-agent"]').click()
  if (step < 1) return
  await page.locator('[data-agent-field="cert"]').click()
  if (step < 2) return
  await page.locator('[data-agent-next]').click()
  await page.locator('.agent-chip', { hasText: '정보처리기사' }).first().click()
  await page.getByLabel('취업 준비').check()
  if (step < 3) return
  await page.locator('[data-agent-next]').click()
  if (step < 3.5) return
  await paintSlots(page)
  if (step < 4) return
  await page.locator('[data-agent-next]').click()
}

// 평일 저녁 20~22시, 토요일 오전 9~12시, 일요일 오후 14~16시를 끌어서 칠해요.
async function paintSlots(page) {
  const ranges = [...[0, 1, 2, 3, 4].map((day) => [day, 20, 21]), [5, 9, 11], [6, 14, 15]]
  for (const [day, from, to] of ranges) {
    const first = page.locator(`[data-slot="${day}-${from}"]`)
    const last = page.locator(`[data-slot="${day}-${to}"]`)
    await first.evaluate((cell) => cell.scrollIntoView({ block: 'center' }))
    const start = await first.boundingBox()
    const end = await last.boundingBox()
    await page.mouse.move(start.x + start.width / 2, start.y + start.height / 2)
    await page.mouse.down()
    await page.mouse.move(end.x + end.width / 2, end.y + end.height / 2, { steps: 6 })
    await page.mouse.up()
  }
  await page.locator('.agent-timetable-scroll').evaluate((box) => {
    const row = box.querySelector('[data-slot="0-8"]').getBoundingClientRect()
    const head = box.querySelector('thead').getBoundingClientRect().height
    box.scrollTop += row.top - box.getBoundingClientRect().top - head
  })
}

async function createRoom(page) {
  const respond = (route, data) => route.fulfill({ json: { success: true, data } })
  const member = { id: 'me', nickname: '청연', petLook: 'WHITE', version: 0 }
  let room
  const entry = () => ({
    room,
    member,
    owned: true,
    passwordRequired: false,
    nicknameRule: room.nicknameRule,
  })
  await page.route('**/api/rooms', (route) => {
    if (route.request().method() !== 'POST') return route.fallback()
    const { name, category, goalMinutes, capacity, description, nicknameRule } = route
      .request()
      .postDataJSON()
    room = {
      id: 'host-example',
      name,
      category,
      goalMinutes,
      capacity,
      description,
      nicknameRule,
      member: true,
      memberCount: 1,
      studyingCount: 0,
    }
    return respond(route, room)
  })
  await page.route('**/api/rooms/host-example/entry', (route) => respond(route, entry()))
  await page.route('**/api/rooms/host-example/participations', (route) =>
    respond(route, { participationId: 'session', displayMode: 'PET', entry: entry() }),
  )
  await page.route('**/api/rooms/host-example', (route) =>
    respond(route, {
      room,
      hostNickname: member.nickname,
      studyingCount: 0,
      achievedCount: 0,
      roomVersion: 0,
      seats: [
        { ...member, me: true, host: true, todaySeconds: 0, state: 'ONLINE', displayMode: 'PET' },
      ],
    }),
  )
  await page.route('**/api/rooms/host-example/activities**', (route) =>
    respond(route, { items: [], nextBeforeId: null }),
  )
  await page.route('**/api/rooms/host-example/notices', (route) =>
    respond(route, {
      ...entry(),
      notices: [],
      hostNickname: member.nickname,
      myMemberId: member.id,
    }),
  )

  await navLink(page, 'together')
  await panel(page).getByRole('button', { name: '+ 방 만들기' }).click()
  const form = panel(page)
  await form.locator('input[name="name"]').fill('새벽 SQL 오답 노트')
  await form.locator('select[name="category"]').selectOption('CERTIFICATE')
  await form.locator('input[name="capacity"]').fill('20')
  await form.locator('input[name="goalHours"]').fill('5')
  await form.locator('input[name="locked"]').check()
  await form.locator('input[name="password"]').fill('1213')
  await form
    .locator('textarea[name="description"]')
    .fill('정처기·SQLD 준비생이 새벽 5시부터 오답 노트를 함께 정리하는 방이에요.')
  await form
    .locator('textarea[name="notice"]')
    .fill('입장하면 상태 메시지에 오늘 정리할 오답 개수를 적어 주세요.')
  await form.locator('input[name="nicknameRule"]').fill('닉네임 뒤에 목표 시험을 붙여 주세요')
}

async function joinEngineer(page, enter) {
  await navLink(page, 'together')
  await panel(page).getByRole('button', { name: '정처기 실기 D-11 합숙 입장' }).click()
  await panel(page).locator('input[name="nickname"]').fill('청연_SQL')
  await panel(page).locator('input[name="status"]').fill('오늘은 SQL 활용 끝내기')
  await panel(page).locator('[data-look="gold"]').click()
  if (enter) {
    await panel(page).getByRole('button', { name: '입장하기' }).click()
    await expect(panel(page).locator('.room-seat').first()).toBeVisible()
  }
}

const GROUPS = [
  {
    dir: '01-입구와-연무장',
    title: '입구와 연무장',
    scenes: [
      ['화산 정문과 로그인', async () => {}, { loggedIn: false }],
      ['연무장', async () => {}],
      ['수련 현황', (page) => showStatusBoard(page)],
      [
        '오늘의 계획',
        async (page) => {
          await showStatusBoard(page)
          await page.getByLabel('오늘의 계획 보기').click()
        },
      ],
      [
        '다가오는 시험',
        async (page) => {
          await showStatusBoard(page)
          await page.getByLabel('오늘의 계획 보기').click()
          await page.getByLabel('다가오는 시험 보기').click()
        },
      ],
      ['수련 선택', (page) => nav(page, '수련')],
      ['하단 메뉴 기록', (page) => nav(page, '수련록')],
      ['하단 메뉴 통계', (page) => nav(page, '순공 통계')],
    ],
  },
  {
    dir: '02-폐관-수련',
    title: '폐관 수련',
    scenes: [
      ['폐관 수련 보상 안내', (page) => chooseTraining(page, '폐관 수련')],
      ['카메라를 연결한 수련 환경', (page) => prepare(page)],
      [
        '수련 장소와 과목 및 집중 시간',
        (page) => prepare(page, { place: 'waterfall', subject: '알고리즘' }),
      ],
      [
        '폐관 수련 카메라 배치 안내',
        async (page) => {
          await prepare(page, { place: 'waterfall', subject: '알고리즘' })
          await page.locator('#yard-panel .prepare-start').click()
        },
      ],
      ['폭포 석굴에서 폐관 수련', startWaterfall],
      [
        '일시정지',
        async (page) => {
          await startWaterfall(page)
          await page.locator('.session-bar').getByRole('button', { name: '일시정지' }).click()
        },
      ],
      [
        '출관 확인',
        async (page) => {
          await startWaterfall(page)
          await page.keyboard.press('Escape')
        },
      ],
      [
        '폐관 수련 상세와 내공 보상',
        async (page) => {
          await startWaterfall(page)
          await page.keyboard.press('Escape')
          await page.locator('#yard-panel [data-action="finish"]').click()
        },
      ],
      [
        '진행 중 수련 복구',
        async (page) => {
          await startWaterfall(page)
          await page.locator('.session-bar').getByRole('button', { name: '일시정지' }).click()
          await page.locator('.session-bar').getByRole('button', { name: '연무장' }).click()
          await chooseTraining(page, '폐관 수련')
        },
      ],
    ],
  },
  {
    dir: '03-운기-조식',
    title: '운기 조식',
    scenes: [
      ['운기 조식 보상 안내', (page) => chooseTraining(page, '운기 조식')],
      [
        '운기 조식 수련 환경',
        (page) => prepare(page, { kind: 'breathing', place: 'plum', subject: '자유 수련' }),
      ],
      ['매화 풍경에서 운기 조식', startBreathing],
      [
        '운기 조식 마치기 확인',
        async (page) => {
          await startBreathing(page)
          await page.keyboard.press('Escape')
        },
      ],
    ],
  },
  {
    dir: '04-수련-일정과-과목',
    title: '수련 일정과 과목',
    scenes: [
      ['주간 수련 일정', (page) => nav(page, '수련 일정')],
      ['날짜를 눌러 하루 일정', (page) => openScheduleDay(page, '2026-12-02')],
      ['하루 일정에서 계획 추가 창', (page) => addPlanOn(page, '2026-12-02', '15:00')],
      [
        '계획을 눌러 수정 창',
        async (page) => {
          await openScheduleDay(page, '2026-12-02')
          await page.locator('[data-schedule-edit="db"]').click()
        },
      ],
      ['과목 관리', (page) => nav(page, '과목 관리')],
      [
        '과목 추가',
        async (page) => {
          await nav(page, '과목 관리')
          await page.locator('#subjects-list-panel [data-open="taxonomy-edit"]').first().click()
        },
      ],
      [
        '시험 탭',
        async (page) => {
          await nav(page, '과목 관리')
          await page.locator('#exams-tab').click()
        },
      ],
    ],
  },
  {
    dir: '05-수련록과-기록-찾기',
    title: '수련록과 기록 찾기',
    scenes: [
      ['수련록 오늘 선택', (page) => nav(page, '수련록')],
      [
        '수련 회차 펼침',
        async (page) => {
          await nav(page, '수련록')
          await page.locator('[data-record-day="2026-12-02"]').click()
          await page.locator('.record-entry').first().click()
        },
      ],
      [
        '회차 상세',
        async (page) => {
          await nav(page, '수련록')
          await page.locator('[data-record-day="2026-12-02"]').click()
          await page.locator('.record-entry').first().click()
          await page.locator('.record-session[open] [data-open="record-detail"]').click()
        },
      ],
      ['기록 찾기', (page) => nav(page, '기록 찾기')],
    ],
  },
  {
    dir: '06-순공-통계',
    title: '순공 통계',
    scenes: [
      ['주간 순공 통계', (page) => nav(page, '순공 통계')],
      [
        '월간 순공 통계',
        async (page) => {
          await nav(page, '순공 통계')
          await page.locator('[data-stats-period="month"]').click()
        },
      ],
    ],
  },
  {
    dir: '07-설정',
    title: '설정',
    scenes: [['설정', (page) => navLink(page, 'settings')]],
  },
  {
    dir: '08-국가자격-시험일정',
    title: '[추가] 국가자격 시험일정 조회',
    scenes: [
      [
        '시험 탭의 시험 정보 찾기',
        async (page) => {
          await nav(page, '과목 관리')
          await page.locator('#exams-tab').click()
          await page.locator('[data-open="qualification-search"]').hover()
        },
      ],
      ['시험일정 조회 창', (page) => openQualification(page)],
      ['종목 검색 결과', (page) => openQualification(page, '정보처리기사')],
      [
        '내 시험으로 추가 확인',
        async (page) => {
          await openQualification(page, '정보처리기사')
          await page.locator('[data-qualification-add$="-1-written"]').click()
        },
      ],
      [
        '추가한 시험과 D-Day',
        async (page) => {
          await openQualification(page, '정보처리기사')
          await page.locator('[data-qualification-add$="-1-written"]').click()
          await page.locator('.qualification-confirm .primary').click()
          await expect(page.locator('.qualification-dialog')).toBeHidden()
          await page.locator('.exam-group summary').click()
        },
      ],
    ],
  },
  {
    dir: '09-24절기-수련-이벤트',
    title: '[추가] 24절기 수련 이벤트',
    scenes: [
      ['평일 수련 현황 (날짜·시각 표시)', (page) => showStatusBoard(page)],
      ['절기 날 수련 현황 (대설)', (page) => showStatusBoard(page), { time: SOLAR_DAY }],
      [
        '절기 날 영물의 안내',
        (page) => askPet(page, '오늘 절기 이벤트 있어?'),
        { time: SOLAR_DAY },
      ],
    ],
  },
  {
    dir: '10-영물-길잡이',
    title: '[추가] 영물 길잡이 챗봇',
    scenes: [
      ['연무장 무인 옆의 영물', async () => {}],
      ['영물을 눌러 질문 입력', (page) => askPet(page)],
      ['말풍선 답변과 바로가기', (page) => askPet(page, '일정은 어떻게 짜?')],
      ['경지 질문 답변', (page) => askPet(page, '경지는 어디서 봐?')],
      [
        '바로가기로 화면 열기',
        async (page) => {
          await askPet(page, '퀘스트는 어디 있어?')
          await page.locator('.pet-bubble-link').click()
        },
      ],
    ],
  },
  {
    dir: '11-무인-성장',
    title: '[추가] 무인 성장 (외관·동작)',
    scenes: [
      ['초상을 눌러 무인 성장 열기', (page) => page.locator('.yard-character-status').hover()],
      ['성장 단계와 익힌 동작', (page) => page.locator('.yard-character-status').click()],
      [
        '얼굴을 눌러 동작 재생 (포권례)',
        async (page) => {
          await page.locator('.yard-character-status').click()
          await page.locator('[data-growth-face]').click()
          await page.waitForTimeout(450)
        },
      ],
      [
        '익힌 동작 보기 (마보 서기)',
        async (page) => {
          await page.locator('.yard-character-status').click()
          await page.locator('[data-motion="stance"]').click()
          await page.waitForTimeout(550)
        },
      ],
    ],
  },
  {
    dir: '12-영웅담',
    title: '[추가] 영웅담 (툰컷)',
    scenes: [
      [
        '하단 메뉴 영웅담',
        async (page) => {
          await page.locator('.yard-navigation [data-open="story"]').hover()
        },
      ],
      ['지금 읽을 수 있는 장', (page) => navLink(page, 'story')],
      [
        '첫 장',
        async (page) => {
          await navLink(page, 'story')
          for (let turn = 0; turn < 3; turn++) {
            await page.getByRole('button', { name: '‹ 이전 장' }).click()
          }
        },
      ],
      [
        '다음 장 잠금 확인',
        async (page) => {
          await navLink(page, 'story')
          await page.locator('[data-story-next]').click()
        },
      ],
    ],
  },
  {
    dir: '13-퀘스트',
    title: '[추가] 일일·주간 퀘스트',
    scenes: [
      ['일일 퀘스트', (page) => navLink(page, 'quests')],
      [
        '완료 보상 받기',
        async (page) => {
          await navLink(page, 'quests')
          const claim = page.locator('.quest-claim').first()
          if (await claim.count()) await claim.click()
        },
      ],
      [
        '주간 퀘스트',
        async (page) => {
          await navLink(page, 'quests')
          await page.locator('#quest-weekly-tab').click()
        },
      ],
    ],
  },
  {
    dir: '14-학습-에이전트',
    title: '[추가] 학습 에이전트',
    scenes: [
      [
        '수련 일정의 학습 에이전트 버튼',
        async (page) => {
          await nav(page, '수련 일정')
          await page.locator('[data-open="study-agent"]').hover()
        },
      ],
      ['첫째 두루마리 · 분야', (page) => agentTo(page, 1)],
      ['둘째 두루마리 · 시험 종류와 직업', (page) => agentTo(page, 2)],
      ['셋째 두루마리 · 주간 시간표', (page) => agentTo(page, 3)],
      ['시간표 칸을 눌러 수련 시간 칠하기', (page) => agentTo(page, 3.5)],
      ['주간 커리큘럼과 학습자료', (page) => agentTo(page, 4)],
      [
        '수련 일정에 담기',
        async (page) => {
          await agentTo(page, 4)
          await page.getByRole('button', { name: '수련 일정에 담기' }).click()
        },
      ],
    ],
  },
  {
    dir: '15-문파-그룹-스터디',
    title: '[추가] 문파 (그룹 스터디)',
    scenes: [
      ['카테고리별 문파 방 목록', (page) => navLink(page, 'together')],
      ['방 만들기와 비밀번호 설정', (page) => createRoom(page)],
      [
        '비밀번호 방 입장 준비',
        async (page) => {
          await navLink(page, 'together')
          await panel(page).getByRole('button', { name: '공시 합격 기원 화산방 입장' }).click()
          await panel(page).locator('input[name="password"]').fill('0412')
          await panel(page).locator('input[name="nickname"]').fill('청연_일행')
        },
      ],
      ['닉네임 규칙과 영물 자리 선택', (page) => joinEngineer(page, false)],
      ['합동 수련방 자리 배치', (page) => joinEngineer(page, true)],
      [
        '방 소개와 공지 답변',
        async (page) => {
          await joinEngineer(page, true)
          await panel(page).locator('.room-notice-bar').click()
          await panel(page)
            .locator('[data-notice="notice-1"] input[name="reply"]')
            .fill('저도 참여해요!')
          await panel(page).locator('[data-notice="notice-1"] input[name="reply"]').press('Enter')
          await panel(page)
            .locator('[data-notice="notice-2"] input[name="reply"]')
            .fill('확인했습니다')
        },
      ],
      [
        '방장 공지 작성',
        async (page) => {
          await createRoom(page)
          await panel(page).getByRole('button', { name: '방 만들기', exact: true }).click()
          await panel(page).getByRole('button', { name: '입장하기' }).click()
          await panel(page).locator('.room-notice-bar').click()
          await panel(page)
            .locator('textarea[name="notice"]')
            .fill(
              '이번 주 토요일 오전 10시에 SQL 오답 30문제를 같이 풀어요. 답은 이 공지 답변으로 남겨 주세요.',
            )
        },
      ],
    ],
  },
  {
    dir: '16-랭킹',
    title: '[추가] 화산파 랭킹',
    scenes: [
      [
        '하단 메뉴 랭킹',
        async (page) => {
          await page.locator('.yard-navigation [data-open="ranking"]').hover()
        },
      ],
      ['누적 내공 랭킹', (page) => navLink(page, 'ranking')],
      [
        '이번 주 내공 랭킹',
        async (page) => {
          await navLink(page, 'ranking')
          await page.locator('#ranking-week-tab').click()
        },
      ],
      ['영물에게 순위 묻기', (page) => askPet(page, '내 순위는 어디서 봐?')],
    ],
  },
]

const slug = (text) =>
  text
    .replace(/[()·,]/g, '')
    .trim()
    .replace(/\s+/g, '-')
const fileName = (index, title) => `${String(index + 1).padStart(2, '0')}-${slug(title)}.webp`

async function open(page, { loggedIn = true, time = NOW } = {}) {
  await page.clock.install({ time: new Date(time.getTime() - 60_000) })
  await page.clock.pauseAt(time)
  await mockApi(page, { loggedIn, time, exams: EXAMS, subjects: SUBJECTS })
  await mockSobaek(page)
  await page.goto(loggedIn ? '/' : '/login')
  if (loggedIn) await expect(page.locator('main.yard')).toBeVisible()
  await page.addStyleTag({
    content:
      '[id^="__vue-devtools"], #__vue-devtools-container__, .dev-login { display: none !important; }',
  })
}

/**
 * 화면 캡처 후 webp 저장
 * 1. 글꼴 로딩과 네트워크 대기
 * 2. png로 찍은 뒤 브라우저 캔버스로 webp 변환
 */
async function capture(page, path, { keepPointer = false } = {}) {
  await page.evaluate(() => document.fonts.ready)
  await page.waitForLoadState('networkidle')
  if (!keepPointer) await page.mouse.move(1919, 1079)
  await page.waitForTimeout(250)
  const overflow = await page
    .locator('html, .app-frame, dialog[open], dialog[open] > .panel-content')
    .evaluateAll((nodes) =>
      nodes
        .filter((el) => el.scrollWidth > el.clientWidth + 1)
        .map((el) => el.className || el.tagName),
    )
  expect(overflow, '화면 가로 넘침').toEqual([])
  const png = await page.screenshot()
  const webp = await page.evaluate(async (base64) => {
    const blob = await (await fetch('data:image/png;base64,' + base64)).blob()
    const bitmap = await createImageBitmap(blob)
    const canvas = new OffscreenCanvas(bitmap.width, bitmap.height)
    canvas.getContext('2d').drawImage(bitmap, 0, 0)
    const out = await canvas.convertToBlob({ type: 'image/webp', quality: 0.9 })
    const bytes = new Uint8Array(await out.arrayBuffer())
    let binary = ''
    for (let index = 0; index < bytes.length; index += 0x8000) {
      binary += String.fromCharCode(...bytes.subarray(index, index + 0x8000))
    }
    return btoa(binary)
  }, png.toString('base64'))
  writeFileSync(path, Buffer.from(webp, 'base64'))
}

const total = GROUPS.reduce((sum, group) => sum + group.scenes.length, 0)

function indexHtml() {
  const frontend = relative(OUT, process.cwd()).split(sep).join('/') || '.'
  const escape = (text) => text.replace(/&/g, '&amp;').replace(/</g, '&lt;')
  const toc = GROUPS.map(
    (group, index) => `<a href="#group-${index + 1}">${escape(group.title)}</a>`,
  ).join('')
  const sections = GROUPS.map((group, index) => {
    const shots = group.scenes
      .map(([title], position) => {
        const src = `${group.dir}/${fileName(position, title)}`
        return `<a class="shot" href="${src}" data-group="${escape(group.title)}"><img width="390" height="844" loading="lazy" src="${src}" alt="${escape(title)}"><span>${escape(title)}</span></a>`
      })
      .join('\n')
    const added = group.title.startsWith('[추가]') ? ' class="added"' : ''
    return `<section id="group-${index + 1}"${added}><h2>${escape(group.title)}</h2><div class="shots">${shots}</div></section>`
  }).join('\n')
  return `<!doctype html><html lang="ko"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1"><title>화산문파 모바일 수련장 ${VERSION} 와이어프레임</title>
<style>
@font-face{font-family:Yeossi;src:url(${frontend}/src/assets/fonts/yeossi-regular.ttf)}
*{box-sizing:border-box}body{margin:0;background:#171f20;color:#f3e8d3;font:16px/1.5 Yeossi,serif;word-break:keep-all}
main{max-width:1560px;margin:auto;padding:48px 52px 72px}
header{display:flex;align-items:baseline;justify-content:space-between;gap:20px;flex-wrap:wrap}
h1{margin:0;font-size:34px}p{margin:8px 0 0;color:#d0c3af}a{color:#f1cb94;text-underline-offset:4px}
nav{display:flex;flex-wrap:wrap;gap:9px 26px;padding:17px 0;margin:20px 0;border-block:1px solid #574e43}
section{scroll-margin-top:20px;margin-top:44px}h2{margin:0 0 15px;font-size:24px;color:#ead5b3}
section.added h2{color:#f0a48f}
.shots{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:22px 18px}
.shot{text-decoration:none}.shot:hover span,.shot:focus-visible span{text-decoration:underline}
.shot img{display:block;width:100%;height:auto;background:#22302f;border:1px solid #574e43}
.shot span{display:block;padding-top:6px;color:#f3e8d3}
@media (max-width:900px){main{padding:24px 16px}.shots{grid-template-columns:minmax(0,1fr)}}
.viewer{width:100vw;max-width:none;height:100dvh;max-height:none;margin:0;padding:0;border:0;background:#0b0f10;color:#f3e8d3}
.viewer[open]{display:grid;grid-template-rows:auto minmax(0,1fr)}
.viewer::backdrop{background:transparent}
.viewer-bar{display:flex;align-items:baseline;gap:14px;padding:14px 20px;border-bottom:1px solid #3c362e}
.viewer-bar small{color:#f0a48f}.viewer-bar strong{font-size:20px;font-weight:400}
.viewer-count{margin-left:auto;color:#d0c3af;font-variant-numeric:tabular-nums}
.viewer-stage{position:relative;display:grid;place-items:center;min-height:0;padding:16px 76px}
.viewer-stage img{display:block;width:auto;height:auto;max-width:calc(100vw - 152px);max-height:calc(100dvh - 100px);object-fit:contain;border:1px solid #574e43}
.viewer button{border:1px solid #6d604f;border-radius:50%;background:rgb(23 31 32 / 85%);color:#f3e8d3;font:26px/1 Yeossi,serif;cursor:pointer}
.viewer button:hover,.viewer button:focus-visible{border-color:#f1cb94;color:#f1cb94;outline:none}
.viewer-prev,.viewer-next{position:absolute;top:50%;width:52px;height:52px;translate:0 -50%}
.viewer-prev{left:14px}.viewer-next{right:14px}
.viewer-close{width:40px;height:40px;font-size:22px}
.viewer-hint{position:absolute;bottom:22px;left:50%;translate:-50% 0;padding:3px 12px;border-radius:12px;background:rgb(23 31 32 / 80%);color:#d0c3af;font-size:13px}
@media (max-width:900px){.viewer-stage{padding:10px}.viewer-stage img{max-width:calc(100vw - 20px)}.viewer-prev,.viewer-next{top:auto;bottom:14px;translate:0}.viewer-hint{display:none}}
</style></head><body><main>
<header><div><h1>화산문파 모바일 수련장 ${VERSION}</h1><p>실행 화면 ${total}장 (390 × 844). 현재 Vue 프론트 기준으로 다시 찍었고, [추가] 묶음은 추가 기능 제안서 화면입니다. 예시 기록·테스트 카메라·예시 API 응답을 사용했습니다.</p></div>
<a href="${frontend}/README.md">Vue 구현 보기</a></header><nav aria-label="화면 목차">${toc}</nav>
${sections}
</main>
<dialog class="viewer" id="viewer" aria-labelledby="viewer-title">
<div class="viewer-bar"><small id="viewer-group"></small><strong id="viewer-title"></strong><span class="viewer-count" id="viewer-count"></span><button class="viewer-close" type="button" data-viewer="close" aria-label="닫기">×</button></div>
<div class="viewer-stage"><button class="viewer-prev" type="button" data-viewer="prev" aria-label="이전 화면">‹</button><img id="viewer-image" alt=""><button class="viewer-next" type="button" data-viewer="next" aria-label="다음 화면">›</button><span class="viewer-hint">← → 이동 · Esc 닫기</span></div>
</dialog>
<script>
(() => {
  const shots = Array.from(document.querySelectorAll('.shot'))
  const viewer = document.getElementById('viewer')
  const image = document.getElementById('viewer-image')
  let current = 0
  let touchX = null
  function show(index) {
    current = (index + shots.length) % shots.length
    const shot = shots[current]
    const img = shot.querySelector('img')
    image.src = shot.getAttribute('href')
    image.alt = img.alt
    document.getElementById('viewer-title').textContent = img.alt
    document.getElementById('viewer-group').textContent = shot.dataset.group
    document.getElementById('viewer-count').textContent = (current + 1) + ' / ' + shots.length
    ;[current - 1, current + 1].forEach((near) => {
      new Image().src = shots[(near + shots.length) % shots.length].getAttribute('href')
    })
  }
  shots.forEach((shot, index) => {
    shot.addEventListener('click', (event) => {
      if (event.ctrlKey || event.metaKey || event.shiftKey || event.button !== 0) return
      event.preventDefault()
      show(index)
      if (!viewer.open) viewer.showModal()
    })
  })
  viewer.addEventListener('click', (event) => {
    const action = event.target.closest('[data-viewer]')?.dataset.viewer
    if (action === 'prev') show(current - 1)
    else if (action === 'next') show(current + 1)
    else if (action === 'close' || event.target.classList.contains('viewer-stage')) viewer.close()
  })
  viewer.addEventListener('keydown', (event) => {
    const moves = { ArrowLeft: current - 1, ArrowRight: current + 1, Home: 0, End: shots.length - 1 }
    if (!(event.key in moves)) return
    event.preventDefault()
    show(moves[event.key])
  })
  viewer.addEventListener('touchstart', (event) => { touchX = event.touches[0].clientX }, { passive: true })
  viewer.addEventListener('touchend', (event) => {
    if (touchX === null) return
    const distance = event.changedTouches[0].clientX - touchX
    touchX = null
    if (Math.abs(distance) > 50) show(current + (distance < 0 ? 1 : -1))
  })
  viewer.addEventListener('close', () => {
    shots[current].focus()
    shots[current].scrollIntoView({ block: 'nearest' })
  })
})()
</script>
</body></html>
`
}

test('목차', () => {
  mkdirSync(OUT, { recursive: true })
  writeFileSync(join(OUT, 'index.html'), indexHtml())
})

for (const group of GROUPS) {
  group.scenes.forEach(([title, scene, options = {}], position) => {
    test(`${group.dir} ${title}`, async ({ page }) => {
      mkdirSync(join(OUT, group.dir), { recursive: true })
      await open(page, options)
      if (group.dir.startsWith('15-')) await mockExampleRoomDirectory(page)
      if (!options.loggedIn && options.loggedIn !== undefined) {
        await expect(page.getByRole('heading', { name: '화산에 들다' })).toBeVisible()
      }
      await scene(page)
      const hover =
        /버튼|열기|하단 메뉴 영웅담|하단 메뉴 랭킹|시험 정보 찾기/.test(title) &&
        !/질문|바로가기/.test(title)
      if (!hover) await page.evaluate(() => document.activeElement?.blur())
      await capture(page, join(OUT, group.dir, fileName(position, title)), { keepPointer: hover })
    })
  })
}
