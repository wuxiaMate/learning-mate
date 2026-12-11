# errors.js

[원본 파일](../../../frontend/src/api/errors.js)

## 역할과 변경 내용

이미 진행 중 수련이 있는 경우의 한국어 오류 문구를 제공한다.

## 핵심 코드

```javascript
// 수정 또는 추가
const MESSAGES = {
  UNSUPPORTED_PROVIDER: '지원하지 않는 로그인 제공자예요.',
  INVALID_OAUTH_STATE: '로그인을 처음부터 다시 시도해 주세요.',
  OAUTH_FAILED: '소셜 로그인에 실패했어요. 처음부터 다시 시도해 주세요.',
  OAUTH_PROVIDER_ERROR: '소셜 로그인 제공자에 연결할 수 없어요.',
  OAUTH_NOT_CONFIGURED: '이 소셜 로그인을 아직 사용할 수 없어요.',
  SIGNUP_SESSION_EXPIRED: '가입 시간이 만료됐어요. 로그인부터 다시 해 주세요.',
  SOCIAL_ACCOUNT_ALREADY_LINKED: '이미 가입된 계정이에요. 다시 로그인해 주세요.',
  RECOVERY_SESSION_EXPIRED: '복구할 수 있는 시간이 지났어요. 로그인부터 다시 해 주세요.',
  TERMS_AGREEMENT_REQUIRED: '약관 동의부터 해 주세요.',
  REQUIRED_TERMS_NOT_AGREED: '필수 항목에 모두 동의해 주세요.',
  TERMS_VERSION_OUTDATED: '약관이 바뀌었어요. 바뀐 내용을 확인하고 다시 동의해 주세요.',
  VALIDATION_FAILED: '입력값을 확인해 주세요.',
  UNAUTHENTICATED: '로그인이 필요해요.',
  NICKNAME_TAKEN: '이미 쓰고 있는 무호예요. 다른 무호를 골라 주세요.',
  USER_NOT_FOUND: '사용자를 찾을 수 없어요.',
```
