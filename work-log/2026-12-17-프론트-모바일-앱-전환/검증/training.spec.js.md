# 두 수련 모드와 복구

[원본 frontend/e2e/training.spec.js](../../../frontend/e2e/training.spec.js) · [작업 기록](../README.md)

## 역할과 변경 내용

수련 선택을 거쳐 준비하고 진행 중 홈 탐색이 사라지는지 확인한다. 기존 시간과 보상 검사를 유지한다.

## 핵심 코드

```javascript
// 수정 · 두 수련 모드와 복구
import { expect, test } from '@playwright/test'
import {
  chooseTraining,
  enterYard,
  openFromNav,
  panel,
  panelTitle,
  selectSubject,
  startTraining,
} from './support.js'

/**
 * 1. 수련 중 연무장에 돌아와도 오늘 순공은 서버의 확정 시간 유지
 * 2. 로컬 출관 상세를 확인한 뒤에도 서버 응답이 바뀌기 전에는 확정 시간 유지
 */
test('폐관 수련: 보상 안내 → 수련 환경 → 카메라 배치 → 수련 → 연무장 → 복구 → 목표 달성 → 출관 → 상세', async ({
  page,
}) => {
  const api = await enterYard(page, { paused: true })
  const dialog = panel(page)
  const yard = page.locator('main.yard')

  await chooseTraining(page, '폐관 수련')
  await expect(panelTitle(page)).toHaveText('폐관 수련')
  await expect(dialog.getByRole('heading', { name: '수련 보상' })).toBeFocused()
  // ... 기존 구현 생략
})
```
