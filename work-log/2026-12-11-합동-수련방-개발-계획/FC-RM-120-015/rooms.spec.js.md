# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

입장 준비 API의 닉네임 규칙과 잘못된 비밀번호를 화면에서 확인하고 올바른 비밀번호로 입장한다.

```javascript
import { expect, test } from '@playwright/test'

test('서버 방의 입장 준비와 비밀번호 검증을 사용해요', async ({ page }) => {
  // ... 준비와 입장 응답 설정 생략
  await expect(dialog.locator('.room-rules li').first()).toHaveText('과목을 붙여 주세요')
  await dialog.locator('input[name="password"]').fill('4477')
  await dialog.getByRole('button', { name: '입장하기' }).click()
  await expect(dialog.locator('.room-join-error')).toHaveText('비밀번호가 맞지 않아요.') // 추가
  // ... 올바른 비밀번호 입장 검증 생략
})
```
