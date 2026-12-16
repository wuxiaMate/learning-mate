# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

방장 공지 작성·고정·해제·삭제와 수련방 공지 바 반영을 화면에서 검증한다.

```javascript
test('방장은 방 설정을 저장하고 수련방 정보를 갱신해요', async ({ page }) => {
  // ... 설정 저장과 공지 작성 생략
  await dialog.getByRole('button', { name: '고정', exact: true }).click()
  await expect(dialog.locator('.room-notice-head .room-tag')).toHaveText('고정')
  await dialog.getByRole('button', { name: '‹ 수련방으로' }).click()
  await expect(dialog.locator('.room-notice-bar')).toContainText('함께 모의고사 풀어요')
  // ... 고정 해제 및 삭제 검증 생략
})
```
