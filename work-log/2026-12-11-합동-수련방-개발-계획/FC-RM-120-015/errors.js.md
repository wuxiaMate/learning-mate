# errors.js

[원본 파일](../../../frontend/src/api/errors.js)

입장 실패 사유를 기능 화면의 안내로 연결한다.

```javascript
const MESSAGES = {
  // ... 기존 오류 생략
  ROOM_FULL: '방 정원이 모두 찼어요.',
  ROOM_ALREADY_PRESENT: '다른 방에서 먼저 나가 주세요.',
  ROOM_NICKNAME_TAKEN: '이 방에 같은 닉네임이 있어요.',
  ROOM_PASSWORD_MISMATCH: '비밀번호가 맞지 않아요.', // 추가
  // ... 기존 오류 생략
}
```
