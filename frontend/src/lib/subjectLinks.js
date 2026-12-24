export const FREE_TRAINING = '자유 수련'

/**
 * 과목 ID를 저장한 데이터에 이름 또는 연결 해제를 반영
 * 1. 이름만 저장된 이전 데이터는 동일한 서버 과목으로 연결
 * 2. 삭제된 과목은 이름과 ID를 함께 비움
 */
export function reconcileSubjectLink(entry, lookup, findId) {
  if (!entry || entry.subjectId === null) return false
  const id = entry.subjectId ?? findId?.(entry.subject)
  if (!id) return false
  const name = lookup(id)
  const newId = name === null ? null : id
  const newName = name === undefined ? entry.subject : (name ?? '')
  if (entry.subjectId === newId && entry.subject === newName) return false
  entry.subjectId = newId
  entry.subject = newName
  return true
}
