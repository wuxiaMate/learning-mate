import client from './client'

/** 1. 취소 신호와 함께 오늘 수련 현황을 요청하고 공통 응답에서 데이터 반환 */
export async function getTodayFocus(signal) {
  const response = await client.get('/stats/focus/today', { signal })
  return response.data.data
}

/**
 * 1. 조회 기간과 선택 상세 날짜·표시 월을 통계 요청에 전달
 * 2. 성공 응답에서 기간 합계와 일별·상세 데이터 반환
 */
export async function getFocusStatistics(params, signal) {
  const response = await client.get('/stats/focus', { params, signal })
  return response.data.data
}

/** 1. 지정한 누적·주간 탭의 최신 화산파 순위표를 요청하고 데이터 반환 */
export async function getHwasanRanking(period, signal) {
  const response = await client.get('/rankings/hwasan', { params: { period }, signal })
  return response.data.data
}
