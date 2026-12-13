import client from './client'

/**
 * 1. 취소 신호와 함께 일일·주간 현황 요청 후 응답 본문 반환
 */
export async function getQuests(signal) {
  const { data } = await client.get('/quests', { signal })
  return data.data
}

/**
 * 1. 선정 코드와 기간·목록 버전만 전송해 서버 판정 결과 반환
 */
export async function claimQuest(code, { periodType, periodStart, catalogVersion }) {
  const { data } = await client.post('/quests/' + encodeURIComponent(code) + '/claim', {
    periodType,
    periodStart,
    catalogVersion,
  })
  return data.data
}
