# support.js · 선언부-주석

[원본](../../../frontend/e2e/support.js) · [작업 기록](../README.md)

support.js의 검증 또는 표시 흐름을 선언부에서 설명한다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
import { expect } from '@playwright/test'
import { mockPlanApi } from './plan-fixtures.js'
import { mockRecordApi } from './record-fixtures.js'
import { mockStatisticsApi } from './statistics-fixtures.js'
// … 기존 구현 생략
export async function startTraining(page, { kind = 'prepare', place, subject, minutes } = {}) {
  const dialog = panel(page)
  await page
// … 기존 구현 생략
  await expect(dialog).toBeHidden()
  await expect(page.locator('main.yard')).toHaveClass(/focus-mode/)
}

// 수정 · support.js의 검증 또는 표시 흐름을 선언부에서 설명한다
/**
 * 1. 일일·주간 탭 및 수령 검증용 진행 상태 생성
 */
function questPage(periodType, count) {
  const daily = periodType === 'DAILY'
  return {
    periodType,
    catalogVersion: 'v1',
```
