import client from './client'

// 백엔드 명세: docs/backend/01-auth.md
// res.data는 Axios가 읽은 응답 본문이고, 그 안의 data는 백엔드 공통 응답에 담긴 결과예요.

// 인가 URL을 받으면 로그인 화면에서 그 주소로 브라우저를 이동시켜요.
export async function getAuthorizeUrl(provider) {
  const res = await client.get(`/auth/oauth/${provider}/authorize-url`)
  return res.data.data.url
}

// Vue 콜백 경로에서 읽은 code와 state를 백엔드 콜백 API에 전달해요.
export async function completeOAuth(provider, code, state) {
  const res = await client.post(`/auth/oauth/${provider}/callback`, { code, state })
  return res.data.data
}

// 가입 1단계: 약관 항목별 결정 제출
// - agreements: [{ type, version, agreed }], version은 조회한 값 그대로
// - 성공 시 204 (본문 없음), 결정은 서버 가입 대기 세션에 보관
export async function agreeSignupTerms(agreements) {
  await client.post('/auth/signup/terms', { agreements })
}

// 가입 2단계 입력 중: 무호 사용 가능 여부 확인
// - 가입 대기 세션이 있어야 함 (없으면 400 SIGNUP_SESSION_EXPIRED)
// - 반환: { available } (이미 쓰는 무호면 false, 대소문자 무시)
export async function checkNickname(nickname) {
  const res = await client.post('/auth/signup/nickname-check', { nickname })
  return res.data.data
}

// 가입 4단계: 무호·직업·문파로 계정 생성 (성공 시 로그인 세션 발급, 201)
// - occupation: lib/occupations.js의 code
// - sect: 지금은 'HWASAN'만 가능
// - 반환: 로그인한 사용자 정보
export async function signup(nickname, occupation, sect) {
  const res = await client.post('/auth/signup', { nickname, occupation, sect })
  return res.data.data
}

// 탈퇴 계정 복구 화면 정보 (콜백이 RECOVERY_AVAILABLE을 준 뒤)
// - 반환: { nickname, recoverableUntil } (recoverableUntil은 ISO 시각)
// - 복구 대기 정보가 없거나 30일이 지났으면 400 RECOVERY_SESSION_EXPIRED
export async function getRecovery() {
  const res = await client.get('/auth/recovery')
  return res.data.data
}

// [복구]: 탈퇴 신청 취소 후 로그인, 반환은 로그인한 사용자 정보
export async function restoreAccount() {
  const res = await client.post('/auth/recovery/restore')
  return res.data.data
}

// [새로 시작]: 옛 계정 영구 삭제 후 가입 대기 시작
// - 반환: { status: 'SIGNUP_REQUIRED', suggestedNickname }
export async function restartAccount() {
  const res = await client.post('/auth/recovery/restart')
  return res.data.data
}

// 요청의 세션 쿠키를 기준으로 현재 로그인한 사용자 정보를 받아요.
export async function getMe() {
  const res = await client.get('/auth/me')
  return res.data.data
}

// 개발용: local 프로필 백엔드에만 있는 테스트 로그인이에요. 소셜 로그인 없이 그 무호의 사용자로 세션을 만들어요.
export async function devLogin(nickname) {
  const res = await client.post('/dev/login', { nickname })
  return res.data.data
}

// 백엔드에 현재 세션을 종료해 달라고 요청해요. 성공하면 본문 없이 204가 와요.
export async function logout() {
  await client.post('/auth/logout')
}
