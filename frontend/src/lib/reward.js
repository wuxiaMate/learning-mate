// 수련 내공 계산 (백엔드 SessionRewardPolicy와 같은 규칙)
const SOLAR_TERM_PERCENT = 150
const GOAL_PERCENT = 120
const PENALTY_PERCENT = 50
const MIN_FOCUS_RATE = 70

/**
 * 순공으로 예상하는 수련 내공
 * 1. 순공을 분으로 내림, 1분 미만이면 0
 * 2. 폐관 수련은 집중률 70% 미만 0.5배, 목표 달성 1.2배 순으로 배율 결정 (운기 조식은 1배)
 * 3. 절기 날이면 1.5배를 곱하고 소수점 버림
 * @param {number} duration 순공(밀리초)
 * @param {number|null} target 목표(밀리초), 운기 조식은 null
 * @param {number} lost 일시정지·자리 비움·판정 불가로 집중하지 않은 시간(밀리초)
 * @param {string|null} solarTerm 오늘 절기 이름
 */
export function trainingReward(duration, target, lost = 0, solarTerm = null) {
  const minutes = Math.floor(duration / 60_000)
  const measured = duration + lost
  const penalized =
    minutes > 0 && target !== null && Math.floor((duration * 100) / measured) < MIN_FOCUS_RATE
  const goalReached = minutes > 0 && target !== null && duration >= target
  const base = penalized ? PENALTY_PERCENT : goalReached ? GOAL_PERCENT : 100
  const percent = solarTerm ? (base * SOLAR_TERM_PERCENT) / 100 : base
  return {
    reward: Math.floor((minutes * percent) / 100),
    penalized,
    goalReached,
    solarTerm: minutes > 0 ? solarTerm : null,
  }
}

/**
 * 배율 사유 문구
 * 1. 집중률 미달이면 0.5배만, 아니면 목표 달성 1.2배 표시 (둘 다면 0.5배만 적용)
 * 2. 절기 수련이면 절기 이름과 1.5배 추가
 */
export function rewardReasons({ penalized, goalReached, solarTerm }) {
  return [
    penalized ? '집중률 70% 미만 0.5배' : goalReached ? '목표 달성 1.2배' : null,
    solarTerm ? `${solarTerm} 수련 1.5배` : null,
  ].filter(Boolean)
}

/** 1. 내공 수치 뒤에 붙일 괄호 문구, 사유가 없으면 빈 문자열 */
export function rewardNote(record) {
  const reasons = rewardReasons(record)
  return reasons.length ? ` (${reasons.join(' · ')})` : ''
}
