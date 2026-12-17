# 수련방 목록과 자리 표시

[원본 frontend/e2e/rooms.spec.js](../../../frontend/e2e/rooms.spec.js) · [작업 기록](../README.md)

## 역할과 변경 내용

예시 방 데이터는 도우미로 통합하고 동의한 카메라 자리의 PNG 대체 표시를 검사한다.

## 핵심 코드

```javascript
// 수정 · 수련방 목록과 자리 표시
import { expect, test } from '@playwright/test'
import { enterYard, mockExampleRoomDirectory, openFromNav, panel, panelTitle } from './support.js'
// ... 기존 구현 생략
test('카메라 모습은 영상 공유 동의가 있어야 들어가고, 공지에 답변을 달아요', async ({ page }) => {
  await enterYard(page)
  await mockExampleRoomDirectory(page)
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '정처기 실기 D-11 합숙 입장' }).click()
  await dialog.locator('input[name="nickname"]').fill('청연_SQL')
  await dialog.locator('input[value="camera"]').check()
  const enter = dialog.getByRole('button', { name: '입장하기' })
  await expect(enter).toBeDisabled()
  await dialog.getByLabel('이 방 멤버에게 카메라 영상 공유에 동의해요').check()
  await enter.click()

  await expect(panelTitle(page)).toHaveText('정처기 실기 D-11 합숙')
  await expect(dialog.locator('[data-seat="me"] img.seat-camera')).toBeVisible()
  await expect(dialog.locator('[data-room-studying]')).toHaveText('6명')
  await dialog.locator('.room-notice-bar').click()
  await expect(panelTitle(page)).toHaveText('방 소개와 공지')
  await expect(dialog.locator('.room-notice-compose')).toHaveCount(0)
  const reply = dialog.locator('[data-notice="notice-1"] input[name="reply"]')
// ... 기존 구현 생략
})
```
