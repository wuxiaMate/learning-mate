# errors.js

[원본 파일](../../../frontend/src/api/errors.js)

방장 위임을 먼저 해야 하는 요청 오류를 화면에 안내한다.

```javascript
const MESSAGES = {
  // ... 기존 오류 생략
  ROOM_HOST_TRANSFER_REQUIRED: '방을 그만두려면 먼저 다른 멤버에게 방장을 넘겨 주세요.', // 추가
  // ... 기존 오류 생략
}
```
