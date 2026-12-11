# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

문파로 나가기 버튼이 현재 참여 ID만 종료하는 요청을 보낸 뒤 목록으로 돌아오는지 검증한다.

```javascript
import { expect, test } from '@playwright/test'

test('서버 방의 입장 준비와 비밀번호 검증을 사용해요', async ({ page }) => {
  // ... 방 입장 준비 생략
  const [exitRequest] = await Promise.all([
    page.waitForRequest(
      (request) => request.method() === 'DELETE' && request.url().includes('/participations/me'),
      { timeout: 5000 },
    ),
    dialog.getByRole('button', { name: '‹ 문파로 나가기' }).click(),
  ])
  expect(new URL(exitRequest.url()).searchParams.get('participationId')).toBe(
    '79066869-78fe-42e8-8e6f-8297b79bfc81',
  ) // 추가
  await expect(panelTitle(page)).toHaveText('문파')
})
```
