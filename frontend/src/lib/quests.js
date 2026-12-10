/**
 * 일일·주간 퀘스트
 * - 일일 퀘스트 8개 중 하루 4개, 주간 퀘스트 45개 중 한 주 15개를 날짜 기준으로 고정 추첨
 * - 진행도는 지표(metric) 값과 목표(goal)를 비교
 */
export const DAILY_COUNT = 4
export const WEEKLY_COUNT = 15

export const DAILY_QUESTS = [
  { id: 'd-focus-30', title: '순공 30분 쌓기', metric: 'todayMinutes', goal: 30, reward: 20 },
  { id: 'd-focus-90', title: '순공 1시간 30분 쌓기', metric: 'todayMinutes', goal: 90, reward: 40 },
  { id: 'd-retreat', title: '폐관 수련 1회 마치기', metric: 'todaySessions', goal: 1, reward: 20 },
  { id: 'd-breathing', title: '운기 조식 1회 하기', metric: 'todayBreathing', goal: 1, reward: 15 },
  { id: 'd-plan', title: '오늘 계획 1개 완료하기', metric: 'todayPlans', goal: 1, reward: 20 },
  { id: 'd-note', title: '수련록에 한 줄 남기기', metric: 'todayNotes', goal: 1, reward: 10 },
  {
    id: 'd-morning',
    title: '아침 9시 전에 수련 시작하기',
    metric: 'todayMorning',
    goal: 1,
    reward: 25,
  },
  { id: 'd-goal', title: '하루 순공 목표 채우기', metric: 'todayGoal', goal: 1, reward: 30 },
]

const weekly = (id, title, metric, goal, reward) => ({ id: `w-${id}`, title, metric, goal, reward })

export const WEEKLY_QUESTS = [
  weekly('focus-300', '이번 주 순공 5시간', 'weekMinutes', 300, 60),
  weekly('focus-600', '이번 주 순공 10시간', 'weekMinutes', 600, 120),
  weekly('focus-900', '이번 주 순공 15시간', 'weekMinutes', 900, 180),
  weekly('focus-1200', '이번 주 순공 20시간', 'weekMinutes', 1200, 240),
  weekly('days-3', '3일 수련하기', 'weekDays', 3, 40),
  weekly('days-4', '4일 수련하기', 'weekDays', 4, 55),
  weekly('days-5', '5일 수련하기', 'weekDays', 5, 70),
  weekly('days-6', '6일 수련하기', 'weekDays', 6, 85),
  weekly('days-7', '7일 내내 수련하기', 'weekDays', 7, 120),
  weekly('sessions-5', '폐관 수련 5회', 'weekSessions', 5, 40),
  weekly('sessions-10', '폐관 수련 10회', 'weekSessions', 10, 80),
  weekly('sessions-15', '폐관 수련 15회', 'weekSessions', 15, 110),
  weekly('sessions-20', '폐관 수련 20회', 'weekSessions', 20, 150),
  weekly('breathing-2', '운기 조식 2회', 'weekBreathing', 2, 25),
  weekly('breathing-4', '운기 조식 4회', 'weekBreathing', 4, 45),
  weekly('breathing-6', '운기 조식 6회', 'weekBreathing', 6, 65),
  weekly('plans-5', '계획 5개 완료', 'weekPlans', 5, 45),
  weekly('plans-10', '계획 10개 완료', 'weekPlans', 10, 90),
  weekly('plans-15', '계획 15개 완료', 'weekPlans', 15, 130),
  weekly('morning-1', '아침 수련 1회', 'weekMorning', 1, 20),
  weekly('morning-3', '아침 수련 3회', 'weekMorning', 3, 50),
  weekly('morning-5', '아침 수련 5회', 'weekMorning', 5, 80),
  weekly('night-1', '밤 10시 이후 수련 1회', 'weekNight', 1, 20),
  weekly('night-3', '밤 10시 이후 수련 3회', 'weekNight', 3, 45),
  weekly('waterfall', '폭포 석굴에서 수련하기', 'placeWaterfall', 1, 30),
  weekly('cave', '사생동에서 수련하기', 'placeCave', 1, 30),
  weekly('chamber', '폐관실에서 수련하기', 'placeChamber', 1, 30),
  weekly('pavilion', '운해정에서 수련하기', 'placePavilion', 1, 30),
  weekly('subjects-2', '과목 2개 이상 수련', 'weekSubjects', 2, 30),
  weekly('subjects-3', '과목 3개 이상 수련', 'weekSubjects', 3, 45),
  weekly('subjects-4', '과목 4개 이상 수련', 'weekSubjects', 4, 60),
  weekly('long-60', '한 번에 60분 수련 1회', 'weekLong60', 1, 35),
  weekly('long-60x3', '한 번에 60분 수련 3회', 'weekLong60', 3, 80),
  weekly('long-90', '한 번에 90분 수련 1회', 'weekLong90', 1, 50),
  weekly('goal-2', '하루 목표 2일 달성', 'weekGoalDays', 2, 40),
  weekly('goal-4', '하루 목표 4일 달성', 'weekGoalDays', 4, 75),
  weekly('goal-6', '하루 목표 6일 달성', 'weekGoalDays', 6, 110),
  weekly('exam-2', '시험 연결 수련 2회', 'weekExamSessions', 2, 30),
  weekly('exam-5', '시험 연결 수련 5회', 'weekExamSessions', 5, 65),
  weekly('note-2', '수련록 정리 2회', 'weekNotes', 2, 25),
  weekly('note-5', '수련록 정리 5회', 'weekNotes', 5, 55),
  weekly('together-1', '합동 수련방 1회 참여', 'weekTogether', 1, 30),
  weekly('together-3', '합동 수련방 3회 참여', 'weekTogether', 3, 70),
  weekly('timelapse-1', '타임랩스 1개 남기기', 'weekTimelapse', 1, 20),
  weekly('timelapse-3', '타임랩스 3개 남기기', 'weekTimelapse', 3, 45),
]

/**
 * 문자열 시드 기반 난수 생성기
 * 1. 시드 문자열을 32비트 해시로 변환
 * 2. mulberry32 방식으로 0~1 난수 반환 함수 생성
 */
function seededRandom(seed) {
  let hash = 1779033703
  for (const char of seed) hash = Math.imul(hash ^ char.charCodeAt(0), 3432918353)
  return () => {
    hash = (hash + 0x6d2b79f5) | 0
    let value = Math.imul(hash ^ (hash >>> 15), 1 | hash)
    value = (value + Math.imul(value ^ (value >>> 7), 61 | value)) ^ value
    return ((value ^ (value >>> 14)) >>> 0) / 4294967296
  }
}

/**
 * 시드 기준 고정 추첨
 * 1. 시드 난수로 목록을 섞음 (Fisher–Yates)
 * 2. 앞에서부터 count개를 원래 순서대로 반환
 */
export function pickQuests(pool, count, seed) {
  const random = seededRandom(seed)
  const order = pool.map((_, index) => index)
  for (let index = order.length - 1; index > 0; index--) {
    const swap = Math.floor(random() * (index + 1))
    ;[order[index], order[swap]] = [order[swap], order[index]]
  }
  return order
    .slice(0, count)
    .sort((a, b) => a - b)
    .map((index) => pool[index])
}

/**
 * 퀘스트 진행 상태
 * 1. 지표 값이 없으면 0으로 처리
 * 2. 목표를 넘으면 목표로 자르고 완료 표시
 */
export function questProgress(quest, metrics) {
  const current = Math.min(metrics[quest.metric] ?? 0, quest.goal)
  return { ...quest, current, done: current >= quest.goal, ratio: current / quest.goal }
}

export function questValue(quest, value) {
  return quest.metric.endsWith('Minutes') ? `${value}/${quest.goal}분` : `${value}/${quest.goal}`
}
