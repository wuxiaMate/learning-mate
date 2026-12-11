# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

실제 수련방 화면의 공지 바부터 소개·답변 표시와 수련방 복귀까지 조작한다.

```javascript
test('서버 방의 입장 준비와 비밀번호 검증을 사용해요', async ({ page }) => {
  // ... 방 입장 생략
  await dialog.getByRole('button', { name: /방 소개·공지/ }).click()
  await expect(dialog.locator('.room-board-info')).toContainText('매일 저녁 모여요.')
  await expect(dialog.locator('.room-notice')).toContainText('고정')
  await expect(dialog.locator('.room-replies')).toContainText('확인했어요.')
  await dialog.getByRole('button', { name: '‹ 수련방으로' }).click()
  // ... 이후 검증 생략
})
```
