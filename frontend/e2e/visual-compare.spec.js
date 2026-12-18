import { mkdirSync } from 'node:fs'
import { pathToFileURL } from 'node:url'
import { join } from 'node:path'
import { expect, test } from '@playwright/test'
import {
  NOW,
  addPlanOn,
  mockApi,
  mockExampleRoomDirectory,
  openFromNav,
  selectSubject,
  showStatusBoard,
} from './support.js'

// 시안(PC 수련장 최종본 v3 index.html)과 Vue 화면을 같은 시각·같은 예시 기록으로 찍어 나란히 비교해요.
// 시안 폴더가 있는 PC에서만 돌아요: PROTOTYPE_DIR=<시안 폴더> npx playwright test visual-compare
const PROTOTYPE_DIR = process.env.PROTOTYPE_DIR
const OUT = process.env.VUE_COMPARE_DIR || join('test-results', 'compare')

test.skip(
  !PROTOTYPE_DIR && !process.env.VUE_COMPARE_DIR,
  'PROTOTYPE_DIR가 없으면 시안 비교를 건너뛰어요.',
)

async function navigate(page, id) {
  const desktop = page.locator('#yard-side')
  if (await desktop.count()) {
    await page.locator('.side-toggle').click()
    const group = { records: '기록', 'record-search': '기록', stats: '통계' }[id]
    if (group) await desktop.locator('summary', { hasText: group }).click()
    if (id !== 'training') await desktop.locator('[data-open="' + id + '"]').click()
    return
  }
  return openFromNav(
    page,
    {
      schedule: '수련 일정',
      taxonomy: '과목 관리',
      records: '수련록',
      'record-search': '기록 찾기',
      stats: '순공 통계',
      together: '문파',
      settings: '설정',
      training: '수련',
    }[id],
  )
}

const prepareSteps = async (page, untilEnvironment) => {
  await page.locator('.training-actions [data-open="prepare"]').click()
  if (untilEnvironment) await page.locator('#yard-panel .prepare-start').click()
}

const SCENES = {
  'yard-status': async () => {},
  'yard-today': async (page) => page.locator('[data-yard-board-step="1"]').click(),
  'yard-exams': async (page) => {
    await page.locator('[data-yard-board-step="1"]').click()
    await page.locator('[data-yard-board-step="1"]').click()
  },
  'nav-training': async (page) => navigate(page, 'training'),
  schedule: async (page) => {
    await navigate(page, 'schedule')
  },
  'schedule-add': async (page, kind) => {
    if (kind === 'vue') {
      await addPlanOn(page, '2026-12-02', '15:00')
      return
    }
    await navigate(page, 'schedule')
    await page.locator('[data-schedule-add="2026-12-02"][data-time="15:00"]').click()
  },
  taxonomy: async (page) => {
    await navigate(page, 'taxonomy')
  },
  'records-month': async (page) => {
    await navigate(page, 'records')
  },
  'records-day-open': async (page) => {
    await navigate(page, 'records')
    await page.locator('[data-record-day="2026-12-02"]').click()
    await page.locator('.record-entry').first().click()
  },
  'record-detail': async (page) => {
    await navigate(page, 'records')
    await page.locator('[data-record-day="2026-12-02"]').click()
    await page.locator('.record-entry').first().click()
    await page.locator('.record-session[open] [data-open="record-detail"]').click()
  },
  'record-search': async (page) => {
    await navigate(page, 'record-search')
  },
  'stats-week': async (page) => {
    await navigate(page, 'stats')
  },
  'stats-month': async (page) => {
    await navigate(page, 'stats')
    await page.locator('[data-stats-period="month"]').click()
  },
  together: async (page) => {
    await navigate(page, 'together')
  },
  settings: async (page) => {
    await navigate(page, 'settings')
  },
  'prepare-intro': async (page) => prepareSteps(page, false),
  'prepare-environment': async (page) => prepareSteps(page, true),
  'breathing-intro': async (page) =>
    page.locator('.training-actions [data-open="breathing"]').click(),
  'focus-session': async (page, kind) => startWaterfall(page, kind),
  'end-confirm': async (page, kind) => {
    await startWaterfall(page, kind)
    await page.keyboard.press('Escape')
  },
  'finish-detail': async (page, kind) => {
    await startWaterfall(page, kind)
    await page.keyboard.press('Escape')
    await page.locator('#yard-panel [data-action="finish"]').click()
  },
  'together-consent': async (page, kind) => {
    await navigate(page, 'together')
    if (kind === 'prototype') await page.locator('.room-list button').nth(1).click()
    else {
      await page.getByRole('button', { name: '정처기 실기 D-11 합숙 입장' }).click()
      await page.locator('input[value="camera"]').check()
    }
  },
}

// 폭포 석굴에서 17분 24초 동안 폐관 수련한 상태 (시안 캡처 '폭포 석굴에서 폐관 수련')
async function startWaterfall(page, kind) {
  await page.locator('.training-actions [data-open="prepare"]').click()
  await page.locator('#yard-panel .prepare-start').click()
  await page.locator('#yard-panel [data-setup-camera]').click()
  await expect(page.locator('#yard-panel .prepare-start')).toBeEnabled()
  await page.locator('#yard-panel input[value="waterfall"]').check()
  if (kind === 'prototype') {
    await page.locator('#yard-panel input[name="subject"]').fill('알고리즘')
  } else {
    await selectSubject(page, '알고리즘')
  }
  await page.locator('#yard-panel .prepare-start').click()
  await page.locator('#yard-panel .prepare-start').click()
  await expect(page.locator('main.yard')).toHaveClass(/focus-mode/)
  await page.clock.fastForward('17:24')
  await expect(page.locator('#elapsed')).toHaveText('17:24')
}

async function open(page, kind) {
  await page.clock.install({ time: new Date(NOW.getTime() - 60_000) })
  await page.clock.pauseAt(NOW)
  if (kind === 'prototype') {
    await page.goto(pathToFileURL(join(PROTOTYPE_DIR, 'index.html')).href)
  } else {
    await mockApi(page)
    await mockExampleRoomDirectory(page)
    await page.goto('/')
  }
}

async function enter(page, kind) {
  if (kind === 'prototype') await page.locator('.gate-login .providers button').first().click()
  await expect(page.locator('main.yard')).toBeVisible()
}

async function settle(page) {
  await page.evaluate(() => document.fonts.ready)
  await page.waitForLoadState('networkidle')
  // 초점 테두리 위치 차이는 비교에서 빼요.
  await page.evaluate(() => document.activeElement?.blur())
  await page.mouse.move(1919, 1079)
}

test.beforeAll(() => mkdirSync(OUT, { recursive: true }))

for (const kind of PROTOTYPE_DIR ? ['prototype', 'vue'] : ['vue']) {
  test(`정문 (${kind})`, async ({ page }) => {
    if (kind === 'prototype') {
      await open(page, kind)
    } else {
      await page.clock.install({ time: NOW })
      await mockApi(page, { loggedIn: false })
      await page.goto('/login')
      await page.locator('.feedback').evaluate((element) => {
        element.textContent = '시안에서는 버튼을 누르면 수련장으로 이동해요.'
      })
    }
    await settle(page)
    await page.screenshot({ path: join(OUT, `gate-${kind}.png`) })
  })

  for (const [name, scene] of Object.entries(SCENES)) {
    test(`${name} (${kind})`, async ({ page }) => {
      await open(page, kind)
      await enter(page, kind)
      if (kind === 'vue' && ['yard-status', 'yard-today', 'yard-exams'].includes(name))
        await showStatusBoard(page)
      if (kind === 'vue' && /^(prepare|breathing|focus|end|finish)-/.test(name))
        await navigate(page, 'training')
      await scene(page, kind)
      await settle(page)
      await page.screenshot({ path: join(OUT, `${name}-${kind}.png`) })
    })
  }
}
