/**
 * 학습 에이전트 (주 단위 커리큘럼)
 * - 분야(자격증·어학·자기계발·NCS)와 답변으로 7일 커리큘럼을 서버 에이전트에 요청
 * - 서버에 닿지 못할 때만 이 파일의 규칙 기반 커리큘럼과 학습자료로 대신 표시
 */
export const AGENT_FIELDS = [
  { id: 'cert', label: '자격증', note: '국가기술자격·국가전문자격 시험 준비' },
  { id: 'language', label: '어학', note: '토익·오픽·JLPT 같은 어학 시험' },
  { id: 'growth', label: '자기계발', note: '독서·코딩·글쓰기 같은 꾸준한 습관' },
  { id: 'ncs', label: 'NCS', note: '공기업 직업기초능력 필기 대비' },
]

export const AGENT_JOBS = ['대학생', '직장인', '취준생']
// 둘째 두루마리 "에이전트에게 요청하기" 최대 글자 수 (서버 검증과 같음)
export const AGENT_REQUEST_MAX = 300
// 커리큘럼을 짜는 동안 차례로 보여 줄 진행 문구
export const AGENT_PROGRESS = ['시간표 확인', '나를 진단하기', '커리큘럼 짜기']
// 수련 일정에 담을 때 쓰는 계획 색
export const AGENT_PLAN_COLOR = 'NAVY'
// 셋째 두루마리 주간 시간표의 시간 칸 (00~23시)
export const AGENT_HOURS = Array.from({ length: 24 }, (_, hour) => hour)

export function slotKey(weekday, hour) {
  return `${weekday}-${hour}`
}

const TOPICS = {
  cert: [
    ['개념', '과목별 핵심 개념 정리'],
    ['기출', '최근 3개년 기출 1회분 풀이'],
    ['오답', '틀린 문제 원인별 오답 노트'],
    ['개념', '약한 과목 집중 보강'],
    ['기출', '시간 재고 모의고사 1회'],
    ['오답', '모의고사 오답과 암기 카드'],
    ['정리', '한 주 회고와 다음 주 범위 정하기'],
  ],
  language: [
    ['듣기', 'Part별 듣기 유형 익히기'],
    ['어휘', '빈출 어휘 60개 암기'],
    ['읽기', '독해 지문 시간 재고 풀기'],
    ['문법', '자주 틀리는 문법 정리'],
    ['실전', '하프 모의고사 1회'],
    ['오답', '모의고사 오답 다시 듣기·읽기'],
    ['정리', '한 주 단어 복습과 점수 기록'],
  ],
  growth: [
    ['계획', '이번 주 목표를 작게 쪼개기'],
    ['실천', '핵심 과제 1차 진행'],
    ['실천', '핵심 과제 2차 진행'],
    ['기록', '배운 것 한 장으로 정리'],
    ['실천', '막힌 부분 다시 시도'],
    ['공유', '결과물 공유하고 피드백 받기'],
    ['정리', '한 주 회고와 다음 목표'],
  ],
  ncs: [
    ['유형', '영역별 대표 유형 익히기'],
    ['속도', '30문항 시간 제한 풀이'],
    ['오답', '오답 유형 분류'],
    ['유형', '자료해석·수리 집중'],
    ['실전', '기업형 모의고사 1회'],
    ['오답', '모의고사 오답 정리'],
    ['정리', '시간 배분 전략 다시 세우기'],
  ],
}

/**
 * 추천 학습자료 목록
 * 1. 분야와 목표로 유튜브 검색 주소 구성
 * 2. 분야별 공식 자료(큐넷·시험 주관처 등) 추가
 */
export function agentMaterials(field, target) {
  const youtube = (query) =>
    'https://www.youtube.com/results?search_query=' + encodeURIComponent(query)
  const items = [
    { kind: '유튜브', title: `${target} 핵심 강의`, url: youtube(`${target} 강의`) },
    { kind: '유튜브', title: `${target} 기출 해설`, url: youtube(`${target} 기출 해설`) },
  ]
  if (field === 'cert') {
    items.push({
      kind: '공식',
      title: '큐넷 시험 일정과 출제 기준',
      url: ['정보처리기사', '정처기'].includes(target)
        ? 'https://www.q-net.or.kr/crf005.do?id=crf00503&jmCd=1320&tabGbn=1'
        : 'https://www.q-net.or.kr',
    })
  }
  if (field === 'language') {
    items.push({
      kind: '공식',
      title: `${target} 시험 주관처 안내`,
      url: youtube(`${target} 시험 안내`),
    })
  }
  if (field === 'ncs') {
    items.push({ kind: '공식', title: 'NCS 국가직무능력표준', url: 'https://www.ncs.go.kr' })
  }
  items.push({ kind: '수련', title: '하루 끝에 수련록 한 줄 회고', url: null })
  return items
}

/**
 * 시간표에서 고른 칸을 요일별 연속 구간으로 묶기
 * 1. 칸 키(요일-시)를 요일별 시각 목록으로 정리
 * 2. 이어지는 시각을 한 구간(시작 시각, 시간 수)으로 합침
 */
export function slotBlocks(slots) {
  const byDay = new Map()
  for (const key of slots) {
    const [weekday, hour] = key.split('-').map(Number)
    byDay.set(weekday, [...(byDay.get(weekday) ?? []), hour])
  }
  const blocks = new Map()
  for (const [weekday, hours] of byDay) {
    const sorted = [...hours].sort((a, b) => a - b)
    const ranges = []
    for (const hour of sorted) {
      const last = ranges.at(-1)
      if (last && last.start + last.hours === hour) last.hours += 1
      else ranges.push({ start: hour, hours: 1 })
    }
    blocks.set(weekday, ranges)
  }
  return blocks
}

/**
 * 주 단위 커리큘럼 생성
 * 1. 시작일부터 7일 동안 날짜별 요일 계산
 * 2. 시간표에서 고른 요일의 연속 구간마다 계획 1개 생성
 * 3. 분야별 주제를 차례로 배치하고 구간 길이를 목표 시간으로 사용
 */
export function buildCurriculum({ field, target, slots, startDate, studyMode, stage }) {
  const topics = TOPICS[field]
  const blocks = slotBlocks(slots)
  const base = new Date(startDate + 'T12:00:00')
  const result = []
  for (let offset = 0; offset < 7; offset++) {
    const date = new Date(base)
    date.setDate(base.getDate() + offset)
    const weekday = (date.getDay() + 6) % 7
    const key = [
      date.getFullYear(),
      String(date.getMonth() + 1).padStart(2, '0'),
      String(date.getDate()).padStart(2, '0'),
    ].join('-')
    for (const range of blocks.get(weekday) ?? []) {
      const [tag, task] = topics[result.length % topics.length]
      const hours = range.hours
      const mock = studyMode === '모의고사'
      const count = hours * (stage === 1 ? 10 : 2) * (mock ? 2 : 1)
      result.push({
        date: key,
        weekday,
        time: `${String(range.start).padStart(2, '0')}:00`,
        end: `${String((range.start + range.hours) % 24).padStart(2, '0')}:00`,
        tag: studyMode || tag,
        title: studyMode
          ? `${target} ${stage === 1 ? '필기' : '실기'} ${studyMode} ${result.length + 1}세트 · ${count}문항`
          : `${target} ${task}`,
        detail: !studyMode
          ? null
          : mock
            ? `${hours * 40}분 제한 풀이 → ${hours * 10}분 채점과 정답률 기록 → ${hours * 10}분 오답 재풀이`
            : `${hours * 20}분 핵심 개념 정리 → ${hours * 30}분 예제 풀이 → ${hours * 10}분 자료 없이 개념 설명`,
        minutes: range.hours * 60,
      })
    }
  }
  return result
}
