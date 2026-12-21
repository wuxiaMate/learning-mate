import { expect, test } from '@playwright/test'
import {
  enterYard,
  openFromNav,
  panel,
  USER,
  selectSubject,
  startTraining,
  chooseTraining,
} from './support.js'

const sizes = [
  [320, 568],
  [360, 740],
  [390, 844],
  [430, 932],
  [768, 1024],
  [1920, 1080],
  [568, 320],
]

for (const [width, height] of sizes) {
  test(`화면 ${width}×${height}에서 메뉴와 주요 화면이 앱 폭 안에 들어온다`, async ({ page }) => {
    await page.setViewportSize({ width, height })
    await enterYard(page, { user: { ...USER, nickname: '화산파최강검객청연일이삼' } })
    const app = await page.locator('.app-frame').boundingBox()
    expect(app.width).toBe(Math.min(450, width))
    expect(app.x).toBeCloseTo((width - app.width) / 2, 0)
    const nav = page.locator('.yard-navigation button')
    await expect(nav).toHaveText(['일정', '기록', '통계', '수련', '퀘스트', '랭킹', '영웅담'])
    const targets = await page
      .locator('.yard-navigation button, .yard-top button, .room-sign')
      .evaluateAll((items) =>
        items.map((el) => {
          const { x, y, width, height } = el.getBoundingClientRect()
          return (
            width >= 44 &&
            height >= 44 &&
            y >= 0 &&
            y + height <= innerHeight + 1 &&
            el.contains(document.elementFromPoint(x + width / 2, y + height / 2))
          )
        }),
      )
    expect(targets).toEqual(Array(11).fill(true))
    await expect(nav.locator('img')).toHaveCount(7)
    await expect
      .poll(() =>
        nav
          .locator('img')
          .evaluateAll((images) =>
            images.every((img) => img.naturalWidth > 0 && img.src.includes('/icons/hwasan/')),
          ),
      )
      .toBe(true)
    for (const label of [
      '일정',
      '기록',
      '통계',
      '수련',
      '퀘스트',
      '랭킹',
      '영웅담',
      '설정',
      '합동 수련방',
      '캐릭터 상태 · 무인 성장 보기',
    ]) {
      await openFromNav(page, label)
      const bounds = await panel(page).boundingBox()
      expect(bounds.width, label).toBeLessThanOrEqual(app.width + 1)
      expect(bounds.y, label).toBeGreaterThanOrEqual(-1)
      expect(bounds.y + bounds.height, label).toBeLessThanOrEqual(height + 1)
      const overflow = await page
        .locator('html,.app-frame,#yard-panel,#yard-panel > .panel-content')
        .evaluateAll((items) => items.map((el) => el.scrollWidth - el.clientWidth))
      expect(Math.max(...overflow), label).toBeLessThanOrEqual(1)
      await panel(page).getByRole('button', { name: '창 닫기', exact: true }).click()
      await expect(panel(page)).toBeHidden()
    }
  })
}

test('화면 회전과 키보드 높이 변화 후에도 선택 날짜와 편집을 유지하고 위쪽 창부터 닫는다', async ({
  page,
}) => {
  await page.setViewportSize({ width: 360, height: 740 })
  await enterYard(page)
  await openFromNav(page, '일정')
  const dialog = panel(page)
  await expect(dialog.locator('.week-board')).toBeInViewport()
  await dialog.locator('.week-board-day').nth(3).click()
  await expect(dialog).toHaveAttribute('data-panel', 'schedule-day')
  await dialog.getByRole('button', { name: '+ 이 날 계획 추가', exact: true }).click()
  const editor = page.locator('.schedule-editor-dialog')
  await expect(editor.locator('[name="date"]')).toHaveValue('2026-12-03')
  await editor.locator('input[name="name"]').fill('화산 검법 정리')
  for (const [width, height] of [
    [740, 360],
    [360, 326],
  ]) {
    await page.setViewportSize({ width, height })
    const save = editor.getByRole('button', { name: '저장', exact: true })
    await save.scrollIntoViewIfNeeded()
    await expect(save).toBeInViewport()
    await expect(editor.locator('input[name="name"]')).toHaveValue('화산 검법 정리')
  }
  await page.goBack()
  await expect(editor).toBeHidden()
  await expect(dialog).toHaveAttribute('data-panel', 'schedule-day')
  await expect(dialog.locator('#schedule-day-label')).toContainText('12월 3일')
  await page.goBack()
  await expect(dialog).toHaveAttribute('data-panel', 'schedule')
  await page.goBack()
  await expect(dialog).toBeHidden()
  await expect(page.locator('main.yard')).toBeVisible()
})

test('수련 환경에서 뒤로 이동하면 안내와 선택을 거쳐 연무장에 복귀한다', async ({ page }) => {
  await enterYard(page)
  await chooseTraining(page, '폐관 수련')
  await panel(page).getByRole('button', { name: '다음' }).click()
  await expect(panel(page).locator('.prepare-environment')).toBeVisible()
  await page.goBack()
  await expect(panel(page).locator('.prepare-intro')).toBeVisible()
  await page.goBack()
  await expect(panel(page)).toHaveAttribute('data-panel', 'training')
  await page.goBack()
  await expect(panel(page)).toBeHidden()
  await expect(page.locator('.yard-navigation')).toBeVisible()
})

for (const kind of ['폐관 수련', '운기 조식']) {
  test(`${kind} 준비의 안내와 카메라 배치는 가운데, 이동 버튼은 맨 아래에 둔다`, async ({
    page,
  }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await enterYard(page)
    await chooseTraining(page, kind)
    const dialog = panel(page)
    const layout = (step) =>
      dialog.evaluate((root, name) => {
        const section = root.querySelector(`[data-setup-step="${name}"]`)
        const box = section.getBoundingClientRect()
        const shown = [...section.children].filter((child) => child.getClientRects().length)
        const first = shown[0].getBoundingClientRect()
        const last = shown.at(-1).getBoundingClientRect()
        const before = getComputedStyle(section, '::before')
        const image =
          before.content === 'none'
            ? 0
            : parseFloat(before.height) + parseFloat(before.marginBottom)
        const content = root.querySelector('.panel-content').getBoundingClientRect()
        const actions = root.querySelector('.prepare-actions').getBoundingClientRect()
        return {
          centered: Math.abs(first.top - image - box.top - (box.bottom - last.bottom)) <= 30,
          padded: first.top - image - box.top > 40,
          bottom: Math.abs(actions.bottom - content.bottom) <= 1,
        }
      }, step)

    await expect(dialog.getByRole('heading', { name: '수련 보상' })).toBeVisible()
    await expect.poll(() => layout('intro')).toEqual({ centered: true, padded: true, bottom: true })
    await dialog.getByRole('button', { name: '다음' }).click()
    await dialog.getByRole('button', { name: '카메라 켜기' }).click()
    await expect(dialog.getByRole('button', { name: '카메라 끄기' })).toBeVisible()
    expect((await layout('environment')).bottom).toBe(true)
    await selectSubject(page, '알고리즘', dialog)
    await dialog.getByRole('button', { name: '다음' }).click()
    await expect(dialog.getByRole('heading', { name: '카메라 배치 방법' })).toBeVisible()
    await expect.poll(() => layout('guide')).toEqual({ centered: true, padded: true, bottom: true })
    await expect(dialog.locator('.prepare-actions button:visible')).toHaveText(['이전', '시작'])
  })
}

test('기록 상세를 닫으면 펼친 항목과 스크롤 위치가 복원된다', async ({ page }) => {
  await page.setViewportSize({ width: 320, height: 568 })
  await enterYard(page)
  await openFromNav(page, '기록')
  const dialog = panel(page)
  await dialog.locator('[data-record-day="2026-12-02"]').click()
  await dialog.locator('.record-entry').first().click()
  const detail = dialog.locator('.record-session[open] [data-open="record-detail"]')
  await detail.scrollIntoViewIfNeeded()
  const scroll = () => page.locator('#yard-panel > .panel-content').evaluate((el) => el.scrollTop)
  const before = await scroll()
  expect(before).toBeGreaterThan(0)
  await detail.click()
  await expect(dialog.locator('.record-detail-body')).toBeVisible()
  await page.goBack()
  await expect(detail).toBeFocused()
  await expect(detail).toBeInViewport()
  expect(Math.abs(before - (await scroll()))).toBeLessThanOrEqual(2)
})

test('수련 중 뒤로가기와 화면 가림, 네트워크 단절·복귀가 종료나 이벤트 중복을 일으키지 않는다', async ({
  page,
  context,
}) => {
  const api = await enterYard(page, { paused: true })
  if (await page.evaluate(() => Boolean(navigator.mediaDevices?.getUserMedia))) {
    await startTraining(page, { kind: 'breathing', subject: '알고리즘' })
  } else {
    // Windows WebKit에는 미디어 장치가 없다. 안내와 개발 모드의 우회 경로를 함께 확인한다.
    await chooseTraining(page, '운기 조식')
    const dialog = panel(page)
    await dialog.getByRole('button', { name: '다음' }).click()
    await dialog.getByRole('button', { name: '카메라 켜기' }).click()
    await expect(dialog.getByText('이 환경에서는 카메라를 열 수 없어요.')).toBeVisible()
    await dialog.getByRole('button', { name: '카메라 없이 테스트' }).click()
    await selectSubject(page, '알고리즘')
    await dialog.getByRole('button', { name: '다음' }).click()
    await dialog.getByRole('button', { name: '시작', exact: true }).click()
    await expect(page.locator('main.yard')).toHaveClass(/focus-mode/)
  }
  const events = () =>
    api.calls.filter((c) => c.type === 'session-events').flatMap((c) => c.body.events)
  // 화면이 가려질 때 keepalive는 진행 중인 전송을 기다리지 않는다.
  // 동일 ID의 재전송 내용과 최종 저장 결과를 모두 확인한다.
  const uniqueEvents = () => [...new Map(events().map((e) => [e.eventId, e])).values()]
  const pauses = () =>
    uniqueEvents()
      .filter((e) => e.type === 'PAUSE')
      .map((e) => e.reason)
  await page.clock.fastForward(10000)
  await page.goBack()
  await expect(panel(page)).toHaveAttribute('data-panel', 'end')
  await page.goBack()
  await expect(panel(page)).toBeHidden()
  await context.setOffline(true)
  await expect(page.getByText('연결이 끊겨 일시정지했어요.')).toBeVisible()
  await context.setOffline(false)
  await expect.poll(pauses).toEqual(['OFFLINE'])
  await page.getByRole('button', { name: '이어서 수련', exact: true }).click()
  await page.clock.fastForward(5000)
  await page.evaluate(() => {
    Object.defineProperty(document, 'hidden', { configurable: true, value: true })
    document.dispatchEvent(new Event('visibilitychange'))
  })
  await expect.poll(pauses).toEqual(['OFFLINE', 'HIDDEN'])
  await page.evaluate(() => {
    delete document.hidden
    document.dispatchEvent(new Event('visibilitychange'))
  })
  await page.getByRole('button', { name: '이어서 수련', exact: true }).click()
  await page.clock.fastForward(5000)
  await expect(page.locator('#elapsed')).toHaveText('00:20')
  expect(api.calls.filter((c) => c.type === 'end-session')).toHaveLength(0)
  const id = api.activeSession.id
  await page.locator('.session-bar').getByRole('button', { name: '마치기' }).click()
  await panel(page).getByRole('button', { name: '마치기' }).click()
  await expect(panel(page).locator('.record-detail-body')).toBeVisible()
  expect(api.calls.filter((c) => c.type === 'end-session')).toHaveLength(1)
  expect(api.records.filter((record) => record.id === id)).toEqual([
    expect.objectContaining({ focusSeconds: 20 }),
  ])
  const saved = uniqueEvents()
  expect(saved.map((e) => e.type)).toEqual(['PAUSE', 'FOCUS', 'PAUSE', 'FOCUS'])
  for (const event of events())
    expect(event).toEqual(saved.find((e) => e.eventId === event.eventId))
})

test.describe('터치 시간표', () => {
  test.use({ hasTouch: true, viewport: { width: 320, height: 568 } })
  test('탭·키보드로 학습 시간을 선택하고 추천 제목과 초안 안내를 확인한다', async ({ page }) => {
    await enterYard(page)
    await openFromNav(page, '일정')
    await page.locator('[data-open="study-agent"]').tap()
    await page.locator('[data-agent-field="cert"]').tap()
    const next = page.locator('[data-agent-next]')
    await next.tap()
    await page.locator('.agent-chip', { hasText: '정보처리기사' }).first().tap()
    await page.getByLabel('취업 준비').check()
    await next.tap()
    const slot = page.locator('[data-slot="0-20"]')
    await slot.tap()
    await expect(slot).toHaveAttribute('aria-pressed', 'true')
    await slot.press('Space')
    await expect(slot).toHaveAttribute('aria-pressed', 'false')
    await slot.press('Enter')
    await next.tap()
    const title = page.locator('.agent-curriculum strong').first()
    await expect(title).toBeVisible()
    expect((await title.boundingBox()).width).toBeGreaterThan(190)
    await page.getByRole('button', { name: '수련 일정에 담기' }).tap()
    await expect(page.getByRole('status').filter({ hasText: '초안에 담았어요' })).toBeVisible()
  })
})
