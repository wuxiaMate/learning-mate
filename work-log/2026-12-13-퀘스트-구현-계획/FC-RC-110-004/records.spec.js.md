# records.spec.js · FC-RC-110-004

[원본](../../../frontend/e2e/records.spec.js) · [작업 기록](../README.md)

수정 후 다시 읽은 본문과 빈 메모 삭제를 확인한다. 본인 수련 상세에서 저장 메모 다시 표시에 사용한다.

## 핵심 구현

```javascript
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'
// … 기존 구현 생략
test('조건을 함께 적용하고 날짜를 선택한 뒤에만 해당 회차를 읽어요', async ({ page }) => {
  const api = await enterYard(page)
  await openFromNav(page, '기록 찾기')
// … 기존 구현 생략
  await dialog.getByRole('button', { name: '‹ 검색 결과' }).click()
  await expect(filters.locator('input[name="title"]')).toHaveValue('기출')
  await expect(dialog.locator('.record-session[open]')).toContainText('DB 기출 풀이')
})
// 수정 · 수정 후 다시 읽은 본문과 빈 메모 삭제를 확인한다

test('수련 메모를 일반 텍스트로 다시 읽고 비워요', async ({ page }) => {
  await enterYard(page)
  const detail = await openFirstDetail(await openToday(page))
  const memo = '<b>복습</b>\n내일 다시 풀기'
  for (const note of [memo, '']) {
    await detail.getByRole('button', { name: '기록 수정' }).click()
    const input = detail.getByLabel('수련 메모')
    if (!note) await expect(input).toHaveValue(memo)
    await input.fill(note)
    await detail.getByRole('button', { name: '저장' }).click()
    if (note) await expect(detail.locator('.record-note')).toHaveText(memo)
    else await expect(detail.locator('.record-note')).toHaveCount(0)
  }
})
```
