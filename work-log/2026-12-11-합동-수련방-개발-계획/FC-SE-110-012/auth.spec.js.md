# auth.spec.js

[원본 파일](../../../frontend/e2e/auth.spec.js)

설정에서 탈퇴 확정을 누르면 탈퇴 API를 호출하고 정문으로 이동하는지 확인한다.

```javascript
test('회원 탈퇴 확인에서 멤버십 종료를 안내하고 정문으로 돌아와요', async ({ page }) => {
  // ... 로그인과 탈퇴 요청 응답 준비 생략
  const confirm = page.getByRole('dialog', { name: '회원 탈퇴를 신청할까요?' })
  await expect(confirm.getByText(/모든 합동 수련방의 멤버십이 종료돼요/)).toBeVisible()
  // ... 탈퇴 신청과 요청 확인 생략
  await expect(page).toHaveURL(/\/login\?reason=logged-out$/)
})
```
