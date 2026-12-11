# training.spec.js

일정에 확정 순공이 표시되는지 확인하고, 입관 재시도와 타 기기 충돌 테스트는 develop의 과목 선택 방식으로 준비한다. [원본 파일](../../../frontend/e2e/training.spec.js)

```javascript
import { expect, test } from '@playwright/test'
import {
  enterYard,
  openFromNav,
  panel,
  panelTitle,
  selectSubject,
  startTraining,
} from './support.js'

// … 기존 구현 생략

  await expect(page.locator('#status-today-duration')).toHaveText('1시간 52분')
  await openFromNav(page, '수련 일정')
  const record = dialog.locator('.schedule-record', { hasText: '폐관 수련' })
  await expect(record).toContainText('계획 없이 한 수련')
  await expect(record).toContainText('26분')
})

// … 기존 구현 생략

test('입관 응답을 받지 못하면 같은 요청으로 재시도해요', async ({ page }) => {
  // … 기존 구현 생략
  // 수정
  await expect(dialog.getByRole('button', { name: '카메라 끄기' })).toBeVisible()
  await selectSubject(page, '알고리즘', dialog)
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '시작' }).click()
  await expect(dialog.getByRole('alert')).toHaveText(
    '입관을 확인하지 못했어요. 다시 시도해 주세요.',
  )
  await expect(page.locator('main.yard')).not.toHaveClass(/focus-mode/)
  await dialog.getByRole('button', { name: '시작' }).click()
  await expect(page.locator('main.yard')).toHaveClass(/focus-mode/)
  expect(api.calls.find(({ type }) => type === 'start-session').body).toEqual(firstRequest)
  expect(firstRequest).toMatchObject({ kind: 'BREATHING', targetSeconds: null })
})

// … 기존 구현 생략

test('입관 중 다른 기기에 먼저 생성된 수련은 안내만 표시해요', async ({ page }) => {
  // … 기존 구현 생략
  // 수정
  await expect(dialog.getByRole('button', { name: '카메라 끄기' })).toBeVisible()
  await selectSubject(page, '알고리즘', dialog)
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '시작' }).click()
  await expect(dialog.getByRole('status')).toHaveText('다른 기기에서 수련 중이에요.')
  await expect(dialog.getByRole('button', { name: '카메라 확인 후 이어하기' })).toHaveCount(0)
})
```
