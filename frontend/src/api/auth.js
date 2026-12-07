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

// 가입 폼에서 입력한 무호를 백엔드에 제출해요.
export async function signup(nickname) {
  const res = await client.post('/auth/signup', { nickname })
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
