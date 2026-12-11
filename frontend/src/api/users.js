import client from './client'

export async function checkMyNickname(nickname, signal) {
  const res = await client.post('/users/me/nickname-check', { nickname }, { signal })
  return res.data.data
}

export async function updateMyNickname(nickname) {
  const res = await client.patch('/users/me/nickname', { nickname })
  return res.data.data
}

export async function withdrawAccount() {
  await client.delete('/users/me')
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
