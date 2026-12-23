/**
 * 단원별 학습 자료
 * - 자료는 서버가 준 단계(steps)와 블록(blocks) 그대로이고 여기서는 표시와 진도에 필요한 계산만 한다
 * - 완료한 자료와 문제는 서버에 계정별로 저장하고, 읽은 단계와 틀린 단계는 이 기기에만 남긴다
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

/** 단원에서 완료할 수 있는 부분과 완료 여부 */
function unitParts({ steps, questions, done }) {
  return {
    ...(steps ? { material: done.includes('material') } : {}),
    ...(questions ? { questions: done.includes('questions') } : {}),
  }
}

/** 단원의 진행 상태: 자료 없음(none), 자료와 문제를 모두 완료(done), 일부만 했거나 읽는 중(now), 시작 전(ready) */
function unitState(owner, stage, { unitKey, steps }, parts) {
  if (!steps) return 'none'
  const checks = Object.values(parts)
  if (checks.every(Boolean)) return 'done'
  const started = checks.some(Boolean) || loadProgress(owner, stage, unitKey, steps).done.length
  return started ? 'now' : 'ready'
}

/**
 * 시험의 과목과 단원 상태
 * 1. 자료가 있는 과목을 앞에 두고 과목마다 단원 번호를 붙임
 * 2. 자료가 있는 단원은 앞 단원을 모두 완료해야 열림(locked), 자료가 없는 단원은 순서에서 제외
 */
export function studySubjects(owner, stage, subjects) {
  const count = ({ units }) => units.filter(({ steps }) => steps).length
  let open = true
  return [...subjects]
    .sort((left, right) => Boolean(count(right)) - Boolean(count(left)))
    .map((subject) => ({
      ...subject,
      units: subject.units.map((unit, index) => {
        const parts = unitParts(unit)
        const state = unitState(owner, stage, unit, parts)
        const locked = !open && ['now', 'ready'].includes(state)
        if (unit.steps && state !== 'done') open = false
        return { ...unit, parts, number: index + 1, state: locked ? 'locked' : state }
      }),
    }))
}

/** 단원의 학습 자료(material)나 기출 문제(questions)를 저장할 파일 이름 */
export function studyFileName(exam, unit, part) {
  return `${exam.name} ${unit.name}${part === 'questions' ? ' 기출 유형 문제' : ''}.pdf`
}

const ORDINALS = ['첫', '두', '세', '네', '다섯', '여섯', '일곱', '여덟', '아홉', '열']

/** 0부터 센 순서를 '첫 번째'처럼 표시 (열 번째 뒤로는 숫자) */
export function courseLabel(index) {
  return ORDINALS[index] ? `${ORDINALS[index]} 번째` : `${index + 1}번째`
}

/** 자료가 있는 단원 수와 완료한 단원 수 */
export function studyCount(subjects) {
  const states = subjects
    .flatMap(({ units }) => units.map(({ state }) => state))
    .filter((state) => state !== 'none')
  return { total: states.length, done: states.filter((state) => state === 'done').length }
}

/** 시험의 전체 진행도(%): 모든 과정의 학습 자료와 기출 문제 중 완료한 비율, 자료가 없으면 null */
export function studyPercent(subjects) {
  const checks = subjects.flatMap(({ units }) => units.flatMap(({ parts }) => Object.values(parts)))
  return checks.length ? Math.floor((checks.filter(Boolean).length / checks.length) * 100) : null
}

export function saveProgress(owner, stage, unitKey, progress) {
  try {
    localStorage.setItem(progressKey(owner, stage, unitKey), JSON.stringify(progress))
  } catch {
    // 저장하지 못해도 학습은 계속한다.
  }
}
