# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

일반 멤버가 Enter로 자기 답변을 추가하고, 자기 답변을 삭제한 뒤 다른 작성자의 답변만 남는 것을 검증한다.

```javascript
test('서버 방의 입장 준비와 비밀번호 검증을 사용해요', async ({ page }) => {
  // ... 방 입장과 공지 조회 생략
  await replyInput.fill('오늘 참여할게요.')
  await replyInput.press('Enter')
  await expect(dialog.locator('.room-replies')).toContainText('오늘 참여할게요.')
  await expect(dialog.getByRole('button', { name: '답변 삭제' })).toHaveCount(1)
  await dialog.getByRole('button', { name: '답변 삭제' }).click()
  await expect(dialog.locator('.room-replies li')).toHaveCount(1)
  // ... 이후 검증 생략
})
```
