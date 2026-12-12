# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

브라우저에서 서버로 정확한 후보와 버전을 보내고 성공 뒤 이전 방장의 위임 버튼이 사라지는지 확인한다.

```javascript
import { expect, test } from '@playwright/test'

test('방장이 다른 멤버에게 방장 권한을 넘겨요', async ({ page }) => {
  // ... 서버 응답과 수련방 준비 생략
  await dialog.getByLabel('새 방장').selectOption(guestMemberId)
  await dialog.getByRole('button', { name: '방장 넘기기' }).click()
  await expect(dialog.locator('.room-status-meta')).toContainText('방장 새 방장') // 추가
  await expect(dialog.getByRole('button', { name: '방장 넘기기' })).toHaveCount(0)
})
```
