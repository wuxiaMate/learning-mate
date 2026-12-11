# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

비밀번호가 있는 서버 방에서 자신의 자리 정보를 별도 API로 저장하고 결과를 확인한다.

```javascript
test('서버 방의 입장 준비와 비밀번호 검증을 사용해요', async ({ page }) => {
  // ... 방 입장과 활동 검증 생략
  await dialog.getByRole('button', { name: '내 자리 설정' }).click()
  await expect(dialog.locator('input[name="password"]')).toHaveCount(0)
  await dialog.locator('input[name="nickname"]').fill('새좌석')
  await dialog.getByRole('button', { name: '내 자리 저장' }).click()
  await expect(dialog.locator('[data-seat="me"]')).toContainText('새좌석')
  // ... 나가기 처리 생략
})
```
