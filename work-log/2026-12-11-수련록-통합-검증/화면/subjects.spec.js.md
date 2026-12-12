# subjects.spec.js

[subjects.spec.js](../../../frontend/e2e/subjects.spec.js)

subjects.spec에서 수련록 통합 검증을 처리한다.

변경된 구현을 아래에 표시했다.

```javascript
  const api = await enterYard(page)
  const dialog = panel(page)
  async function openRecord() {
    await openFromNav(page, '수련록')
    await dialog.locator('[data-record-day][aria-current="date"]').click()
    await dialog.locator('.record-entry', { hasText: 'DB 기출 풀이' }).click()
    await dialog.getByRole('button', { name: '상세히 보기 ›' }).click()
    return dialog.locator('.record-detail-body')
  }
```
