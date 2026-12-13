# quests.spec.js · FC-YD-100-006

[원본](../../../frontend/e2e/quests.spec.js) · [작업 기록](../README.md)

재접속한 화면의 지급일 합계를 확인한다. 한국 날짜별 지급 원장으로 연무장 오늘 내공 표시에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel } from './support.js'
// … 기존 구현 생략
test('수령 후와 새로고침 후 캐릭터 내공이 같아요', async ({ page }) => {
  const api = await enterYard(page)
  api.growth.innerPower = 980
  await openFromNav(page, '퀘스트')
  await panel(page).locator('.quest-claim').click()
  for (let i = 0; i < 2; i++) {
    if (i) await page.reload()
// 수정 · 재접속한 화면의 지급일 합계를 확인한다
    await expect(page.locator('.today-power')).toHaveText('오늘 내공 20')
    await expect(page.locator('.yard-rank')).toHaveText('이류')
    await expect(page.locator('.yard-rank-note')).toContainText('2000')
    await expect(page.locator('.yard-character-info progress')).toHaveAttribute('value', '1000')
  }
})
```
