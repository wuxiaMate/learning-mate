# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

서버 자리 응답의 공지, 한국 날짜 기준 표기, 목표 달성, 수련 중 수를 브라우저에서 확인한다.

```javascript
import { expect, test } from '@playwright/test'

test('서버 방의 입장 준비와 비밀번호 검증을 사용해요', async ({ page }) => {
  // ... 방 목록·입장·자리 응답 설정 생략
  await expect(dialog.locator('.room-notice-bar')).toContainText('오늘 공지')
  await expect(dialog.locator('.room-seat').first()).toContainText('2:00:00') // 추가
  await expect(dialog.locator('.room-seat').first()).toContainText('목표 달성')
  await expect(dialog.locator('[data-room-studying]')).toHaveText('1명')
})

```
