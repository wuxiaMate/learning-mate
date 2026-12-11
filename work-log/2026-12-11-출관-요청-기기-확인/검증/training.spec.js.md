# training.spec.js

응답 유실 후 재시도한 출관에 동일한 종료 시각과 시작 기기 UUID가 포함되는지 확인한다. [원본 파일](../../../frontend/e2e/training.spec.js)

```javascript
import { expect, test } from '@playwright/test'
import {

// ... 기존 구현 생략
// 수정
  expect(api.calls.filter(({ type }) => type === 'end-session')).toEqual([
    {
      type: 'end-session',
      sessionId: firstSession,
      clientDeviceId: await page.evaluate(() =>
        localStorage.getItem('learning-mate-client-device-id'),
      ),
      endedAt: firstEnd,
    },
  ])
// ... 기존 구현 생략
```
