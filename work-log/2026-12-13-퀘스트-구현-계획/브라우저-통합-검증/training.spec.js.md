# training.spec.js · 브라우저-통합-검증

[원본](../../../frontend/e2e/training.spec.js) · [작업 기록](../README.md)

복구 창이 닫히고 실제 타이머가 보인 뒤 가상 시계를 이동한다. 실서버 두 기기 수령 검증과 모의 테스트 격리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
import { expect, test } from '@playwright/test'
import {
// … 기존 구현 생략
test('서버의 같은 기기 수련을 로컬 기록 없이 복구하고 오래 끊긴 시간과 카메라 오류를 안내해요', async ({
  page,
}) => {
// … 기존 구현 생략
  await expect(
    dialog.getByText('2분 넘게 연결되지 않은 시간은 순공에 포함하지 않았어요.'),
  ).toBeVisible()
  await dialog.getByRole('button', { name: '카메라 확인 후 이어하기' }).click()
// 수정 · 복구 창이 닫히고 실제 타이머가 보인 뒤 가상 시계를 이동한다
  await expect(dialog).toBeHidden()
  await expect(page.locator('#elapsed')).toBeVisible()
  await expect(page.locator('#elapsed')).toHaveText('02:00')
  await page.clock.runFor(3000)
  await expect(page.locator('#elapsed')).toHaveText('02:03')
})

```
