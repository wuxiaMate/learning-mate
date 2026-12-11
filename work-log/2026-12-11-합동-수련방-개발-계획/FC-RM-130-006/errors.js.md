# errors.js

[원본 파일](../../../frontend/src/api/errors.js)

방장 전용 API와 위임 후보 관련 오류의 화면 문구를 추가한다.

```javascript
const MESSAGES = {
  // ... 기존 오류 생략
  ROOM_HOST_REQUIRED: '방장만 할 수 있어요.', // 추가
  ROOM_MEMBER_NOT_FOUND: '방 멤버를 찾을 수 없어요.',
  // ... 기존 오류 생략
}
```
