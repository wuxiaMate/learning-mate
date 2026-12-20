import client from './client'

/** 로그인 세션으로 안내를 요청하고, 말풍선을 닫으면 호출을 취소한다. */
export async function askSobaek(prompt, signal) {
  const response = await client.post('/sobaek/guide', prompt, { signal, timeout: 30000 })
  return response.data.data
}
