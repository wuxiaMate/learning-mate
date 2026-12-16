# quests.spec.js · FC-YD-100-003

[원본](../../../frontend/e2e/quests.spec.js) · [작업 기록](../README.md)

수령과 재접속 후 캐릭터 일치를 검사한다. 캐릭터에 회원별 잔액과 다음 경지 표시에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel } from './support.js'
// … 기존 구현 생략
test('첫 수령 승급만 알리고 목록 재조회 때는 반복하지 않아요', async ({ page }) => {
  const api = await enterYard(page)
  api.promotion = 'IRYU'
// … 기존 구현 생략
  await openFromNav(page, '퀘스트')
  await expect(panel(page).locator('.claimed')).toHaveCount(2)
  await expect(panel(page).locator('.quest-promotion')).toHaveCount(0)
})
// 수정 · 수령과 재접속 후 캐릭터 일치를 검사한다

test('수령 후와 새로고침 후 캐릭터 내공이 같아요', async ({ page }) => {
  const api = await enterYard(page)
  api.growth.innerPower = 980
  await openFromNav(page, '퀘스트')
  await panel(page).locator('.quest-claim').click()
  for (let i = 0; i < 2; i++) {
    if (i) await page.reload()
    await expect(page.locator('.yard-rank')).toHaveText('이류')
    await expect(page.locator('.yard-rank-note')).toContainText('2000')
    await expect(page.locator('.yard-character-info progress')).toHaveAttribute('value', '1000')
  }
})
```
