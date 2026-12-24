import client from './client'

export async function checkMyNickname(nickname, signal) {
  const res = await client.post('/users/me/nickname-check', { nickname }, { signal })
  return res.data.data
}

export async function updateMyNickname(nickname) {
  const res = await client.patch('/users/me/nickname', { nickname })
  return res.data.data
}

// 직업 입력·변경, occupation은 lib/occupations.js의 code
export async function updateMyOccupation(occupation) {
  const res = await client.patch('/users/me/occupation', { occupation })
  return res.data.data
}

export async function pendingTerms() {
  const res = await client.get('/users/me/terms')
  return res.data.data
}

export async function acceptTerms(agreements) {
  await client.post('/users/me/terms', { agreements })
}

export async function withdrawAccount() {
  const res = await client.delete('/users/me')
  if (res.status === 204) return false
  const url = res.data.data.url
  if (!url) throw new Error('소셜 인증 주소를 받지 못했어요.')
  window.location.assign(url)
  return true
}

export async function getDailyGoals() {
  const res = await client.get('/users/me/daily-goals')
  return res.data.data
}

export async function putTodayDailyGoal(goalMinutes) {
  const res = await client.put('/users/me/daily-goals/today', { goalMinutes })
  return res.data.data
}

export async function getMarketingConsent() {
  const res = await client.get('/users/me/marketing-consent')
  return res.data.data
}

export async function putMarketingConsent(agreed, version) {
  const res = await client.put('/users/me/marketing-consent', { agreed, version })
  return res.data.data
}
