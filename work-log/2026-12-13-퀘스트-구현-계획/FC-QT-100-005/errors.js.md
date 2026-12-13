# errors.js · FC-QT-100-005

[원본](../../../frontend/src/api/errors.js) · [작업 기록](../README.md)

서버 오류마다 재확인 안내를 표시한다. 수령 재검증과 원장·내공 단일 지급 구현에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
// … 기존 구현 생략
const MESSAGES = {
  UNSUPPORTED_PROVIDER: '지원하지 않는 로그인 제공자예요.',
  INVALID_OAUTH_STATE: '로그인을 처음부터 다시 시도해 주세요.',
// … 기존 구현 생략
  ROOM_VIDEO_CONSENT_REQUIRED: '이 방에서 카메라 영상 공유에 동의해 주세요.',
  SESSION_ALREADY_ACTIVE: '이미 진행 중인 수련이 있어요.',
  SESSION_ALREADY_ENDED: '이미 끝난 수련이에요.',
  INVALID_EVENT_TIME: '수련 이벤트 시각을 확인해 주세요.',
// 수정 · 서버 오류마다 재확인 안내를 표시한다
  QUEST_NOT_COMPLETED: '아직 퀘스트를 다 채우지 못했어요',
  QUEST_EXPIRED: '퀘스트 기간이나 목록이 바뀌었어요. 다시 확인해 주세요.',
  QUEST_NOT_SELECTED: '선정된 퀘스트가 아니에요.',
  SESSION_NOT_FOUND: '수련을 찾을 수 없어요.',
  SESSION_ON_OTHER_DEVICE: '다른 기기에서 수련 중이에요.',
  SUBJECT_LIMIT: '과목이 너무 많아요.',
  EXAM_NOT_FOUND: '시험을 찾을 수 없어요.',
  PLAN_NOT_FOUND: '계획을 찾을 수 없어요.',
```
