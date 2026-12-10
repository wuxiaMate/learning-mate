import client from './client'

/**
 * 국가자격 시험일정 조회
 * - 서버가 한국산업인력공단 국가자격 시험일정 조회 서비스(공공데이터포털)를 대신 호출
 * - 응답: 종목별 회차와 필기·실기 원서접수, 시험, 합격 발표 일자
 */
export async function searchExamSchedules({ keyword, year }) {
  const response = await client.get('/qualifications/exam-schedules', {
    params: { keyword, year },
  })
  return response.data.data
}
