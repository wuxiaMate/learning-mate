import { mkdirSync } from 'node:fs'
import { pathToFileURL } from 'node:url'
import { join } from 'node:path'
import { expect, test } from '@playwright/test'
import { NOW, mockApi, selectSubject } from './support.js'

// 시안(PC 수련장 최종본 v3 index.html)과 Vue 화면을 같은 시각·같은 예시 기록으로 찍어 나란히 비교해요.
// 시안 폴더가 있는 PC에서만 돌아요: PROTOTYPE_DIR=<시안 폴더> npx playwright test visual-compare
const PROTOTYPE_DIR = process.env.PROTOTYPE_DIR
const OUT = join('test-results', 'compare')

test.skip(!PROTOTYPE_DIR, 'PROTOTYPE_DIR가 없으면 시안 비교를 건너뛰어요.')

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
  'nav-training': async (page) => page.locator('.side-toggle').click(),
  schedule: async (page) => {
    await page.locator('.side-toggle').click()
    await page.locator('#yard-side [data-open="schedule"]').click()
  },
  'schedule-add': async (page) => {
    await page.locator('.side-toggle').click()
    await page.locator('#yard-side [data-open="schedule"]').click()
    await page.locator('[data-schedule-add="2026-12-02"][data-time="15:00"]').click()
  },
  taxonomy: async (page) => {
    await page.locator('.side-toggle').click()
    await page.locator('#yard-side [data-open="taxonomy"]').click()
  },
  'records-month': async (page) => {
    await page.locator('.side-toggle').click()
    await page.locator('#yard-side summary', { hasText: '기록' }).click()
    await page.locator('#yard-side [data-open="records"]').click()
  },
  'records-day-open': async (page) => {
    await page.locator('.side-toggle').click()
    await page.locator('#yard-side summary', { hasText: '기록' }).click()
    await page.locator('#yard-side [data-open="records"]').click()
    await page.locator('[data-record-day="2026-12-02"]').click()
    await page.locator('.record-entry').first().click()
  },
  'record-detail': async (page) => {
    await page.locator('.side-toggle').click()
    await page.locator('#yard-side summary', { hasText: '기록' }).click()
    await page.locator('#yard-side [data-open="records"]').click()
    await page.locator('[data-record-day="2026-12-02"]').click()
    await page.locator('.record-entry').first().click()
    await page.locator('.record-session[open] [data-open="record-detail"]').click()
  },
  'record-search': async (page) => {
    await page.locator('.side-toggle').click()
    await page.locator('#yard-side summary', { hasText: '기록' }).click()
    await page.locator('#yard-side [data-open="record-search"]').click()
  },
  'stats-week': async (page) => {
    await page.locator('.side-toggle').click()
    await page.locator('#yard-side summary', { hasText: '통계' }).click()
    await page.locator('#yard-side [data-open="stats"]').click()
  },
  'stats-month': async (page) => {
    await page.locator('.side-toggle').click()
    await page.locator('#yard-side summary', { hasText: '통계' }).click()
    await page.locator('#yard-side [data-open="stats"]').click()
    await page.locator('[data-stats-period="month"]').click()
  },
  together: async (page) => {
    await page.locator('.side-toggle').click()
    await page.locator('#yard-side [data-open="together"]').click()
  },
  settings: async (page) => {
    await page.locator('.side-toggle').click()
    await page.locator('#yard-side [data-open="settings"]').click()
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
  'together-consent': async (page) => {
    await page.locator('.side-toggle').click()
    await page.locator('#yard-side [data-open="together"]').click()
    await page.locator('.room-list button').nth(1).click()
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

for (const kind of ['prototype', 'vue']) {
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
      await scene(page, kind)
      await settle(page)
      await page.screenshot({ path: join(OUT, `${name}-${kind}.png`) })
    })
  }
}
