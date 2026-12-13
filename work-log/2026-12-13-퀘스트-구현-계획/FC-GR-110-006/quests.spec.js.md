# quests.spec.js · FC-GR-110-006

[원본](../../../frontend/e2e/quests.spec.js) · [작업 기록](../README.md)

부족량의 변화와 정확히 도달한 시점의 해금을 확인한다. 잠긴 장의 실제 필요 내공과 해금 경계 반영에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel } from './support.js'
// … 기존 구현 생략
test('이류에 도달하면 영웅담 여섯 번째 쪽을 바로 읽어요', async ({ page }) => {
  const api = await enterYard(page)
  api.growth.innerPower = 980
// … 기존 구현 생략
  await openFromNav(page, '영웅담')
  await expect(panel(page).locator('.story-heading')).toContainText('6 / 7')
  await expect(panel(page).locator('.story-dots .locked')).toHaveCount(1)
})
// 수정 · 부족량의 변화와 정확히 도달한 시점의 해금을 확인한다

test('영웅담이 요구하는 경지까지의 부족량을 표시하고 경계에서 열어요', async ({ page }) => {
  const api = await enterYard(page)
  api.growth.innerPower = 1000
  await page.reload()
  await openFromNav(page, '영웅담')
  await panel(page).locator('[data-story-next]').click()
  await expect(page.locator('.story-lock-progress')).toContainText('2,000 더')
  api.growth.innerPower = 2999
  await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange')))
  await expect(page.locator('.story-lock-progress')).toContainText('내공 1 더')
  api.growth.innerPower = 3000
  await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange')))
  await expect(page.locator('.story-lock-dialog')).toHaveCount(0)
  await expect(panel(page).locator('.story-heading')).toContainText('7 / 7')
})
```
