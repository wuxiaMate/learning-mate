import { getStudyMaterials, saveStudyCompletion } from '@/api/studyAgent'

/** 예전에 이 기기에만 남긴 완료 표시, 부분을 나누기 전에 완료한 단원은 단원 번호만 있음 */
function deviceCompletions(key) {
  try {
    const saved = JSON.parse(localStorage.getItem(key))
    return Array.isArray(saved) ? saved : null
  } catch {
    return null
  }
}

/**
 * 시험의 과목·단원과 내 완료 표시 불러오기
 * 1. 이 기기에 남은 예전 완료 표시가 있으면 서버로 한 번 옮기고 지움
 * 2. 옮기지 못하면 지우지 않고 다음에 다시 시도
 */
export async function loadStudyUnits(owner, stage, signal) {
  const subjects = await getStudyMaterials(stage, signal)
  const key = `study-complete:${owner}:${stage}`
  const saved = deviceCompletions(key)
  if (!saved) return subjects
  try {
    for (const { unitKey, steps, questions, done } of subjects.flatMap(({ units }) => units)) {
      for (const part of [steps && 'material', questions && 'questions'].filter(Boolean)) {
        const checked = saved.includes(unitKey) || saved.includes(`${unitKey}:${part}`)
        if (checked && !done.includes(part)) await saveStudyCompletion(stage, unitKey, part, true)
      }
    }
    localStorage.removeItem(key)
    return await getStudyMaterials(stage, signal)
  } catch {
    return subjects
  }
}
