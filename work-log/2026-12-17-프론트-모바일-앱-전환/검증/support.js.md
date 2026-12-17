# 공통 화면 이동과 테스트 데이터

[원본 frontend/e2e/support.js](../../../frontend/e2e/support.js) · [작업 기록](../README.md)

## 역할과 변경 내용

실제 홈 버튼과 상위 화면을 통해 이동한다. 캡처와 수련방 동작 검사가 같은 방 목록을 쓴다.

## 핵심 코드

```javascript
// 수정 · 공통 화면 이동과 테스트 데이터
import { expect } from '@playwright/test'
import { mockPlanApi } from './plan-fixtures.js'
import { mockRecordApi } from './record-fixtures.js'
import { mockStatisticsApi } from './statistics-fixtures.js'
// ... 기존 구현 생략
export async function openFromNav(page, label) {
  const entry =
    {
      '수련 일정': '일정',
      '과목 관리': '일정',
      수련록: '기록',
      '기록 찾기': '기록',
      '순공 통계': '통계',
      문파: '합동 수련방',
    }[label] ?? label
  await page.getByRole('button', { name: entry, exact: true }).click()
  await expect(panel(page)).toBeVisible()
  if (['과목 관리', '기록 찾기'].includes(label))
    await panel(page).getByRole('button', { name: label, exact: true }).click()
}

export async function chooseTraining(page, label) {
  await openFromNav(page, '수련')
  await panel(page).getByRole('button', { name: label, exact: true }).click()
}

export function panel(page) {
  return page.locator('#yard-panel')
}

export function panelTitle(page) {
  return page.locator('#panel-title')
}
```
