# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

방장 설정에서 비밀번호 유지 요청과 변경된 방 이름 표시를 확인한다.

```javascript
test('방장은 방 설정을 저장하고 수련방 정보를 갱신해요', async ({ page }) => {
  // ... 응답과 방 입장 생략
  await dialog.getByText('방 설정', { exact: true }).click()
  await dialog.getByLabel('방 이름', { exact: true }).fill('설정 후 방')
  await dialog.getByRole('button', { name: '방 설정 저장' }).click()
  await expect(panelTitle(page)).toHaveText('설정 후 방')
})
```
