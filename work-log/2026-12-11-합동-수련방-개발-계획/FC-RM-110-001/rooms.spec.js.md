# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

생성 폼이 서버로 요청을 보내고, 방장이 비밀번호를 다시 입력하지 않고 준비 화면을 열며, 생성한 방이 목록에 표시되는지 검증한다.

```javascript
import { expect, test } from '@playwright/test'

test('방을 서버에 만들고 방장 입장 준비로 이동해요', async ({ page }) => {
  // ... 서버 응답과 폼 입력 생략
  expect(request.postDataJSON()).toMatchObject({
    category: 'LANGUAGE',
    capacity: 4,
    password: '0042',
    firstNotice: '내일은 6시에 모여요',
  }) // 추가
  await expect(panelTitle(page)).toHaveText('입장 준비')
  // ... 응답 이후 화면 검증 생략
})
```
