import client from './client'

// 약관 조회 API (로그인 없이 호출 가능)

// 가입 시 동의받는 항목 목록
// - 항목: { type, title, required, version, summary?, content }
export async function getTerms() {
  const res = await client.get('/terms')
  return res.data.data
}

// 개인정보 처리방침 { title, version, content }
export async function getPrivacyPolicy() {
  const res = await client.get('/terms/privacy-policy')
  return res.data.data
}
