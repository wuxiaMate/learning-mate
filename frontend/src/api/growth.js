import client from './client'

/** 1. 내공 획득 내역을 최신순 20건씩 조회, before에는 이전 응답의 next 전달 */
export async function getInnerPowerHistory(before, signal) {
  const response = await client.get('/growth/history', {
    params: before ? { before } : {},
    signal,
  })
  return response.data.data
}
