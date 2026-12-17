# 모바일 회귀 검사

[원본 frontend/e2e/mobile.spec.js](../../../frontend/e2e/mobile.spec.js) · [작업 기록](../README.md)

## 역할과 변경 내용

일곱 화면 크기와 실제 탭, 회전, 키보드 높이, 편집창, 기록 복귀, 화면 가림, 오프라인을 검사한다.

## 핵심 코드

```javascript
// 추가 · 모바일 회귀 검사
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
    expect(targets).toEqual(Array(10).fill(true))
    await expect(nav.locator('img')).toHaveCount(7)
    await expect
      .poll(() =>
        nav
          .locator('img')
          .evaluateAll((images) =>
            images.every((img) => img.naturalWidth > 0 && img.src.includes('.png')),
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
// ... 기존 구현 생략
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
```
