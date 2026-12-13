# quests.spec.js · FC-GR-100-002

[원본](../../../frontend/e2e/quests.spec.js) · [작업 기록](../README.md)

단계 전환과 마지막 경지 표시를 검증한다. 성장 단계와 동작을 실시간 내공에 연결에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel } from './support.js'
// … 기존 구현 생략
test('수령 후와 새로고침 후 캐릭터 내공이 같아요', async ({ page }) => {
  const api = await enterYard(page)
  api.growth.innerPower = 980
// … 기존 구현 생략
    await expect(page.locator('.yard-rank-note')).toContainText('2000')
    await expect(page.locator('.yard-character-info progress')).toHaveAttribute('value', '1000')
  }
})
// 수정 · 단계 전환과 마지막 경지 표시를 검증한다

test('수령으로 성장 단계와 익힌 동작이 바뀌고 최고 단계도 표시해요', async ({ page }) => {
  const api = await enterYard(page)
  api.growth.innerPower = 880
  await openFromNav(page, '퀘스트')
  await panel(page).locator('.quest-claim').click()
  await expect(page.locator('.yard-stage')).toHaveText('1.9단계')
  await page.keyboard.press('Escape')
  await page.locator('.yard-character-status').click()
  await expect(panel(page).locator('#growth-current')).toContainText('1.9단계')
  await expect(panel(page).locator('[data-motion]')).toHaveCount(3)
  await expect(panel(page).locator('.growth-next')).toContainText('2단계까지 100')
  api.growth.innerPower = 120000
  await page.reload()
  await page.locator('.yard-character-status').click()
  await expect(panel(page).locator('.growth-next')).toContainText('최고 단계')
})
```
