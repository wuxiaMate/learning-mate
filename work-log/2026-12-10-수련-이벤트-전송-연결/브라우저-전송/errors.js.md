# errors.js

[원본 파일](../../../frontend/src/api/errors.js)

종료된 수련과 이벤트 시각 오류에 대응하는 화면 문구를 등록한다.

```javascript
// 수정
const MESSAGES = {

// ... 기존 구현 생략

  SESSION_ALREADY_ACTIVE: '이미 진행 중인 수련이 있어요.',
  SESSION_ALREADY_ENDED: '이미 끝난 수련이에요.',
  INVALID_EVENT_TIME: '수련 이벤트 시각을 확인해 주세요.',
  SESSION_NOT_FOUND: '수련을 찾을 수 없어요.',
  SESSION_ON_OTHER_DEVICE: '다른 기기에서 수련 중이에요.',
```
