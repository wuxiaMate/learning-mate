import client from './client'

export async function getInformationExams() {
  const response = await client.get('/study-agent/information-exams')
  return response.data.data
}

/**
 * 학습 에이전트 시험 종목 검색
 * - 서버가 한국산업인력공단 국가자격 종목 목록(공공데이터)에서 이름·별칭으로 검색
 * - 응답: 종목 코드, 이름, 등급, 직무분야, 시험 단계(필기·실기), 에이전트 맞춤 여부
 */
export async function searchStudyTargets(query, signal) {
  const response = await client.get('/study-agent/targets', { params: { q: query }, signal })
  return response.data.data
}

/**
 * 1주일 커리큘럼 생성
 * - 서버가 에이전트(GMS)로 짜고, 실패하면 기본 커리큘럼으로 대신 짜서 응답
 * - 생성에 수십 초가 걸릴 수 있어 제한시간을 길게 둠
 */
export async function createStudyCurriculum(body, signal) {
  const response = await client.post('/study-agent/curricula', body, { signal, timeout: 60000 })
  return response.data.data
}

export async function getStudyProgress(stage, signal) {
  const response = await client.get('/study-agent/progress', { params: { stage }, signal })
  return response.data.data
}

export async function saveStudyResult(id, feedback) {
  await client.put('/study-agent/progress/' + id, feedback)
}

/** 고친 계획의 시간 배분과 이어 볼 강의 구간을 다시 계산 (AI 미사용, 저장하지 않음) */
export async function recalculateCurriculum(body) {
  const response = await client.post('/study-agent/curricula/recalculate', body, { timeout: 15000 })
  return response.data.data
}

/** 커리큘럼 전체를 수련 일정에 저장 (겹치면 409 PLAN_OVERLAP, 하나도 저장하지 않음) */
export async function saveCurriculum(body) {
  const response = await client.post('/study-agent/curricula/save', body, { timeout: 30000 })
  return response.data.data
}

/** 담은 계획의 할 일과 강의 (에이전트로 담지 않은 계획은 null) */
export async function getStudyPlanGuide(planId, signal) {
  const response = await client.get('/study-agent/plans/' + planId, { signal })
  return response.data.data
}
