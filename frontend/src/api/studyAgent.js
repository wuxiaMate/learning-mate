import client from './client'

/** 종목 코드의 회차별 시험 일정 (공공데이터를 받지 못했으면 unavailable) */
export async function getExamSchedules(code, signal) {
  const response = await client.get('/study-agent/exam-schedules', { params: { code }, signal })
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

/** 필기(1)·실기(2)의 시험 형식과 합격 기준, 후기로 정리한 공부법·책·강의 */
export async function getStudyNote(stage, signal) {
  const response = await client.get('/study-agent/notes', { params: { stage }, signal })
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

/** 자료실에 보여 줄 과목과 단원 (steps가 0이면 아직 자료가 없는 단원, questions는 기출 유형 문제가 있는지, done은 내가 완료한 부분) */
export async function getStudyMaterials(stage, signal) {
  const response = await client.get('/study-agent/materials', { params: { stage }, signal })
  return response.data.data
}

/** 단원의 학습 자료(material)나 기출 유형 문제(questions)를 완료로 표시하거나 취소 */
export async function saveStudyCompletion(stage, unitKey, part, done) {
  await client.put(`/study-agent/materials/${unitKey}/completion`, { stage, part, done })
}

/** 내려받을 PDF의 주소: 단원의 학습 자료, 단원의 기출 유형 문제, 추가 학습자료 */
export const studyPdf = {
  material: (unitKey) => `/study-agent/materials/${unitKey}/pdf`,
  questions: (unitKey) => `/study-agent/materials/${unitKey}/questions/pdf`,
  extra: (id) => `/study-agent/extras/${id}/pdf`,
}

/** PDF를 받아 파일로 저장 (문제지와 추가 자료는 서버가 그때 인쇄해 몇 초 걸림) */
export async function saveStudyPdf(url, params, fileName) {
  const response = await client.get(url, { params, responseType: 'blob', timeout: 45000 })
  const link = document.createElement('a')
  link.href = URL.createObjectURL(response.data)
  link.download = fileName
  link.click()
  window.setTimeout(() => URL.revokeObjectURL(link.href), 60000)
}

/** 단원 하나의 학습 자료 (아직 만들지 않은 단원은 null) */
export async function getStudyMaterial(stage, unitKey, signal) {
  const response = await client.get('/study-agent/materials/' + unitKey, {
    params: { stage },
    signal,
  })
  return response.data.data
}

/** 단원의 내 추가 학습자료 목록, unitKey가 없으면 필기나 실기의 모든 단원 (kind: CONCEPT·QUESTIONS, status: CREATING·READY·FAILED) */
export async function getStudyExtras(stage, unitKey, signal) {
  const response = await client.get('/study-agent/extras', { params: { stage, unitKey }, signal })
  return response.data.data
}

/** 다 만든 추가 학습자료 하나 (단원 자료와 같은 단계와 블록) */
export async function getStudyExtra(id) {
  const response = await client.get('/study-agent/extras/' + id)
  return response.data.data
}

/** 문제은행에서 고른 난이도(easy·normal·hard)의 10문제를 뽑아 추가 문제지로 저장 */
export async function createStudyQuestions(body) {
  const response = await client.post('/study-agent/extras/questions', body)
  return response.data.data
}

/** 추가 개념집 만들기 시작 (만드는 중인 자료를 바로 응답, 완성은 목록으로 확인) */
export async function createStudyExtra(body) {
  const response = await client.post('/study-agent/extras', body)
  return response.data.data
}

/** 담은 계획의 할 일과 강의 (에이전트로 담지 않은 계획은 null) */
export async function getStudyPlanGuide(planId, signal) {
  const response = await client.get('/study-agent/plans/' + planId, { signal })
  return response.data.data
}
