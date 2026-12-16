# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

서버 응답을 기준으로 다른 카테고리 선택 시 방이 표시되고, 마감된 방의 입장 버튼이 비활성화되는지 확인한다.

```javascript
import { expect, test } from '@playwright/test'

test('서버의 카테고리별 방 목록과 정원 마감을 표시해요', async ({ page }) => {
  // ... 방 목록 응답 설정 생략
  const dialog = panel(page)
  await expect(dialog.getByText(/첫 방을 만들어 보세요/)).toBeVisible()
  await dialog.locator('[data-room-category="코딩"]').click()
  await expect(dialog.locator('.room-card')).toHaveCount(1)
  await expect(dialog.getByRole('button', { name: '서버의 코딩방 입장' })).toBeDisabled()
  await expect(dialog.locator('.room-card')).toContainText('2/2명') // 추가
})
```
