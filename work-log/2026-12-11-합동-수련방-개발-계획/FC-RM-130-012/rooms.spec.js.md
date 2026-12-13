# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

실제 브라우저에서 활동 목록을 열면 서버의 닉네임이 화면에 보이는지 확인한다.

```javascript
test('서버 방의 입장 준비와 비밀번호 검증을 사용해요', async ({ page }) => {
  // ... 방 준비와 입장 확인 생략
  await dialog.getByText('방 활동', { exact: true }).click()
  await expect(dialog.getByText('검수님이 입장했어요.')).toBeVisible() // 추가
  // ... 나가기 확인 생략
})
```
