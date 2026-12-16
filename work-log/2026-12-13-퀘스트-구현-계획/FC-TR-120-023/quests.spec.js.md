# quests.spec.js · FC-TR-120-023

[원본](../../../frontend/e2e/quests.spec.js) · [작업 기록](../README.md)

패널 재진입 시 승급 메시지 중복을 검사한다. 경지 도달 시 최초 수령에만 승급 연출 표시에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel } from './support.js'
// … 기존 구현 생략
test('받기 연속 클릭과 응답 유실 뒤 서버 상태를 다시 읽어요', async ({ page }) => {
  const api = await enterYard(page)
  await openFromNav(page, '퀘스트')
// … 기존 구현 생략
  await button.click()
  await expect(dialog.locator('.claimed')).toHaveCount(2)
  await expect(dialog.getByText('수령 결과를 확인해 주세요.')).toBeVisible()
})
// 수정 · 패널 재진입 시 승급 메시지 중복을 검사한다

test('첫 수령 승급만 알리고 목록 재조회 때는 반복하지 않아요', async ({ page }) => {
  const api = await enterYard(page)
  api.promotion = 'IRYU'
  await openFromNav(page, '퀘스트')
  await panel(page).locator('.quest-claim').click()
  await expect(panel(page).locator('.quest-promotion')).toHaveText('이류 경지에 올랐어요!')
  await page.keyboard.press('Escape')
  await expect(panel(page)).toBeHidden()
  await openFromNav(page, '퀘스트')
  await expect(panel(page).locator('.claimed')).toHaveCount(2)
  await expect(panel(page).locator('.quest-promotion')).toHaveCount(0)
})
```
