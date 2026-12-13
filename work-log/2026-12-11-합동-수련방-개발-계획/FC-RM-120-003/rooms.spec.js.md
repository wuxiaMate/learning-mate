# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

이전 방에서 영상 동의 후 돌아와도 같은 방과 새 방에서 영물로 시작하는지 검증한다.

```javascript
import { expect, test } from '@playwright/test'

test('카메라 모습은 영상 공유 동의가 있어야 들어가고, 공지에 답변을 달아요', async ({ page }) => {
  // ... 카메라 입장과 공지 답변 검증 생략
  await dialog.getByRole('button', { name: '정처기 실기 D-11 합숙 입장' }).click()
  await expect(dialog.locator('.room-footer')).toContainText('영물로 앉음') // 추가
  await dialog.getByRole('button', { name: '‹ 문파로 나가기' }).click()
  await dialog.getByRole('button', { name: '공시 합격 기원 화산방 입장' }).click()
  await expect(panelTitle(page)).toHaveText('입장 준비')
  await expect(dialog.locator('input[value="pet"]')).toBeChecked()
  await expect(dialog.locator('input[value="camera"]')).not.toBeChecked()
})

```
