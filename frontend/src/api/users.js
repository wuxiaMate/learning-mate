import client from './client'

export async function checkMyNickname(nickname, signal) {
  const res = await client.post('/users/me/nickname-check', { nickname }, { signal })
  return res.data.data
}

export async function updateMyNickname(nickname) {
  const res = await client.patch('/users/me/nickname', { nickname })
  return res.data.data
}
