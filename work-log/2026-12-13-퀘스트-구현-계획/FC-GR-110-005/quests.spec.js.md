# quests.spec.js · FC-GR-110-005

[원본](../../../frontend/e2e/quests.spec.js) · [작업 기록](../README.md)

지급 직후 열람 범위를 확인한다. 회원의 실제 경지에 따라 영웅담 열람 범위 갱신에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel } from './support.js'
// … 기존 구현 생략
test('수령으로 성장 단계와 익힌 동작이 바뀌고 최고 단계도 표시해요', async ({ page }) => {
  const api = await enterYard(page)
  api.growth.innerPower = 880
// … 기존 구현 생략
  await page.reload()
  await page.locator('.yard-character-status').click()
  await expect(panel(page).locator('.growth-next')).toContainText('최고 단계')
})
// 수정 · 지급 직후 열람 범위를 확인한다

test('이류에 도달하면 영웅담 여섯 번째 쪽을 바로 읽어요', async ({ page }) => {
  const api = await enterYard(page)
  api.growth.innerPower = 980
  await openFromNav(page, '퀘스트')
  await panel(page).locator('.quest-claim').click()
  await expect(page.locator('.yard-rank')).toHaveText('이류')
  await page.keyboard.press('Escape')
  await openFromNav(page, '영웅담')
  await expect(panel(page).locator('.story-heading')).toContainText('6 / 7')
  await expect(panel(page).locator('.story-dots .locked')).toHaveCount(1)
})
```
