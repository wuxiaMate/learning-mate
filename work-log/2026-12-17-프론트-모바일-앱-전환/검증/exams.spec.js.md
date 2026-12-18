# 시험 목록 빈 상태

[원본 frontend/e2e/exams.spec.js](../../../frontend/e2e/exams.spec.js) · [작업 기록](../README.md)

## 역할과 변경 내용

현황판과 시험 탭의 같은 문구를 구분해 올바른 영역을 검사한다.

## 핵심 코드

```javascript
// 수정 · 시험 목록 빈 상태
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'

test('시험을 날짜순으로 표시하고 한국 시간 자정이 지나면 지난 시험으로 옮겨요', async ({
  page,
}) => {
  await enterYard(page, {
    time: new Date('2026-12-02T23:59:30+09:00'),
    paused: true,
    exams: [
      { id: 'far', name: '필기 시험', examDate: '2026-12-05', subjectIds: [] },
      { id: 'older', name: '1차 모의고사', examDate: '2026-11-30', subjectIds: [] },
      { id: 'now', name: '실기 시험', examDate: '2026-12-02', subjectIds: [] },
      { id: 'old', name: '2차 모의고사', examDate: '2026-12-01', subjectIds: [] },
    ],
  })
  await openFromNav(page, '과목 관리')
  const dialog = panel(page)
  await dialog.getByRole('tab', { name: '시험' }).click()
  const tab = dialog.getByRole('tabpanel', { name: '시험' })
  await expect(tab.getByRole('listitem').locator('strong')).toHaveText(['실기 시험', '필기 시험'])
  await expect(tab.getByText('D-Day', { exact: true })).toBeVisible()
  await expect(tab.getByText('D-3', { exact: true })).toBeVisible()
  await expect(tab.getByText('2차 모의고사')).toBeHidden()
  await tab.getByText('지난 시험', { exact: true }).click()
  await expect(tab.locator('details strong')).toHaveText(['2차 모의고사', '1차 모의고사'])
  await page.clock.fastForward(60_000)
  await expect(tab.locator('details strong')).toHaveText([
    '실기 시험',
    '2차 모의고사',
    '1차 모의고사',
  ])
  await expect(tab.getByText('D-2', { exact: true })).toBeVisible()
})
```
