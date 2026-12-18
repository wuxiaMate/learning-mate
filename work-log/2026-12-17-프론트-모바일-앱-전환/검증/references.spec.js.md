# 예시 화면 접근

[원본 frontend/e2e/references.spec.js](../../../frontend/e2e/references.spec.js) · [작업 기록](../README.md)

## 역할과 변경 내용

하단 수련 선택과 준비를 거쳐 카메라 및 복구 예시의 이동을 확인한다.

## 핵심 코드

```javascript
// 수정 · 예시 화면 접근
import { expect, test } from '@playwright/test'
import { chooseTraining, enterYard, panel, panelTitle, startTraining } from './support.js'

test('복구 예시에서 카메라 판정 예시 장면들을 오가고, 연결되지 않은 버튼은 예시로 꺼 둬요', async ({
  page,
}) => {
  await enterYard(page, { paused: true })
  await startTraining(page, { subject: '알고리즘' })
  await page.clock.fastForward('05:00')
  await page.locator('.session-bar').getByRole('button', { name: '일시정지' }).click()
  await page.locator('.session-bar').getByRole('button', { name: '연무장' }).click()
  await chooseTraining(page, '폐관 수련')

  const dialog = panel(page)
  await dialog.getByRole('button', { name: '카메라 복구 예시' }).click()
  await expect(panelTitle(page)).toHaveText('복구 확인')
// ... 기존 구현 생략
})
```
