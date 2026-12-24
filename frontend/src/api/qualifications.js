import client from './client'

/**
 * 국가자격 시험일정 조회
 * - 서버가 한국산업인력공단 큐넷의 정보처리기사 일정을 대신 조회 (다른 종목은 빈 목록)
 * - 응답: 회차별 필기·실기 원서접수, 시험, 합격 발표 일자 (일정이 없는 단계는 null)
 */
export async function searchExamSchedules({ keyword, year }) {
  const response = await client.get('/qualifications/exam-schedules', {
    params: { keyword, year },
  })
  return response.data.data
}
