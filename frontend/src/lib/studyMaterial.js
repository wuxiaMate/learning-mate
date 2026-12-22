/**
 * 단원별 학습 자료
 * - 자료는 서버가 준 단계(steps)와 블록(blocks) 그대로이고 여기서는 표시와 진도에 필요한 계산만 한다
 * - 읽은 단계와 틀린 단계, 완료한 단원은 서버에 저장하지 않고 이 기기에만 남긴다
 */

// 공부 시간은 자료의 분량으로 계산한 예상값이다.
const PACE = { charsPerMinute: 200, example: 3, quiz: 2, recall: 1 }
const LEVEL = { easy: 1, normal: 1.25, hard: 1.5 }
export const FREQUENCY = {
  high: '기출에 자주 나와요',
  mid: '기출에 가끔 나와요',
  base: '최근 기출에는 드물지만 출제 범위예요',
}

/**
 * 계획에 맞는 학습 자료의 단원 번호
 * 1. 개념 계획의 단원(s2-0 등)만 해당, 복습·이어 하기·직접 만든 계획은 ''
 * 2. 모의고사의 s2-0은 과목 전체를 뜻하므로 제외
 */
export function materialKey({ stage, studyMode, unitKey }) {
  return stage && studyMode === '개념' && /^[a-z]+\d+-\d+$/.test(unitKey ?? '') ? unitKey : ''
}

// 학습 자료와 비법 노트를 준비한 종목 (정보처리기사)
export const STUDY_CODE = '1320'

/** 시험 이름으로 자료의 단계(필기 1, 실기 2) 찾기, 자료를 준비하지 않은 시험은 0 */
export function examStage(name) {
  if (!name.replace(/\s/g, '').includes('정보처리기사')) return 0
  return name.includes('실기') ? 2 : 1
}

/** 단계 하나의 예상 시간(분): 글자 수, 예제, 문제 수에 난이도 반영 */
export function stepMinutes({ blocks, level }) {
  let minutes = 0
  let text = ''
  for (const block of blocks) {
    if (block.type === 'quiz') minutes += PACE.quiz
    else if (block.type === 'recall') minutes += PACE.recall
    else if (block.type === 'sql' || block.type === 'code') minutes += PACE.example
    else {
      const rows = (block.rows ?? []).flatMap((row) => (Array.isArray(row) ? row : row.items))
      const { text: body, title, items = [], columns = [] } = block
      text += [body, title, ...items, ...columns, ...rows].join('')
    }
  }
  minutes += text.replace(/\s/g, '').length / PACE.charsPerMinute
  return Math.ceil(minutes * (LEVEL[level] ?? 1))
}

/** 글을 조각으로 나눔: `백틱`은 코드, **별표 두 개**는 강조 */
export function richParts(text) {
  return text
    .split('`')
    .flatMap((part, index) =>
      index % 2
        ? [{ tag: 'code', text: part }]
        : part
            .split('**')
            .map((piece, bold) => ({ tag: bold % 2 ? 'strong' : 'span', text: piece })),
    )
    .filter((part) => part.text)
}

const progressKey = (owner, stage, unitKey) => `study-material:${owner}:${stage}:${unitKey}`

/** 이 기기에 남긴 진도 읽기 (자료가 바뀌어 없어진 단계는 제외, 읽을 수 없으면 처음부터) */
export function loadProgress(owner, stage, unitKey, count) {
  const valid = (list) =>
    Array.isArray(list) ? list.filter((step) => Number.isInteger(step) && step < count) : []
  try {
    const saved = JSON.parse(localStorage.getItem(progressKey(owner, stage, unitKey)))
    return { done: valid(saved?.done), missed: valid(saved?.missed) }
  } catch {
    return { done: [], missed: [] }
  }
}

const completeKey = (owner, stage) => `study-complete:${owner}:${stage}`

function completedUnits(owner, stage) {
  try {
    const saved = JSON.parse(localStorage.getItem(completeKey(owner, stage)))
    return Array.isArray(saved) ? saved : []
  } catch {
    return []
  }
}

/** 단원의 학습 완료 표시와 취소 */
export function completeUnit(owner, stage, unitKey, done) {
  const others = completedUnits(owner, stage).filter((key) => key !== unitKey)
  try {
    localStorage.setItem(
      completeKey(owner, stage),
      JSON.stringify(done ? [...others, unitKey] : others),
    )
  } catch {
    // 저장하지 못해도 화면은 계속 쓴다.
  }
}

/** 단원의 진행 상태: 완료를 누름(done), 자료 없음(none), 화면으로 읽는 중(now), 시작 전(ready) */
export function unitState(owner, stage, { unitKey, steps }) {
  if (completedUnits(owner, stage).includes(unitKey)) return 'done'
  if (!steps) return 'none'
  return loadProgress(owner, stage, unitKey, steps).done.length ? 'now' : 'ready'
}

export function saveProgress(owner, stage, unitKey, progress) {
  try {
    localStorage.setItem(progressKey(owner, stage, unitKey), JSON.stringify(progress))
  } catch {
    // 저장하지 못해도 학습은 계속한다.
  }
}
