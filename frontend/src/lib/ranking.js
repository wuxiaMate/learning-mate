import { SAMPLE_GROWTH, growthStage } from './growth'

/**
 * 화산파 내공 랭킹
 * - 문파는 화산파 하나만 가정, 화산파 문하생끼리 내공 순으로 순위 집계
 * - 누적 내공 순위와 이번 주 얻은 내공 순위 두 가지
 * - TODO(API 연결): 랭킹 API가 생기면 서버 순위로 교체. 지금은 예시 순위
 */
export const SECT_NAME = '화산파'
export const SECT_MEMBERS = 128
export const MY_NICKNAME = '청연'

const TOTAL_ROWS = [
  [1, '매화검존', 18_420, 0, 41.5],
  [2, '암향부동', 16_905, 1, 38.2],
  [3, '이십사수', 15_230, -1, 35.0],
  [4, '청풍명월', 11_870, 2, 29.4],
  [5, '자하신공', 10_440, 0, 27.1],
  [6, '운해비검', 9_315, -2, 22.6],
  [7, '낙화유수', 8_120, 1, 25.3],
  [8, '묵향', 6_760, -1, 19.8],
  [9, '홍매', 5_980, 3, 21.0],
  [10, '송학', 5_430, 0, 16.4],
  [45, '설화', 712, 1, 7.2],
  [46, '취죽', 695, -1, 5.9],
  [47, MY_NICKNAME, SAMPLE_GROWTH.power, 2, 6.3],
  [48, '백운', 664, -2, 4.8],
  [49, '소연', 651, 0, 6.0],
]

const WEEK_ROWS = [
  [1, '홍매', 1_260, 4, 21.0],
  [2, '매화검존', 1_204, -1, 41.5],
  [3, '낙화유수', 1_115, 2, 25.3],
  [4, '암향부동', 1_088, -2, 38.2],
  [5, '자하신공', 960, 0, 27.1],
  [6, '이십사수', 931, -2, 35.0],
  [7, '청풍명월', 905, 1, 29.4],
  [8, '진해', 842, 6, 18.7],
  [9, '운해비검', 790, -3, 22.6],
  [10, '송학', 744, 0, 16.4],
  [19, '설화', 402, 3, 7.2],
  [20, '소연', 391, -1, 6.0],
  [21, MY_NICKNAME, 386, 5, 6.3],
  [22, '취죽', 370, -2, 5.9],
  [23, '운검', 355, 0, 5.1],
]

// 누적 내공으로 경지를 구할 때 쓰는 주간 랭킹 문하생의 누적 내공
const TOTAL_POWER = {
  ...Object.fromEntries(TOTAL_ROWS.map(([, name, power]) => [name, power])),
  진해: 5_120,
  운검: 640,
}

/**
 * 랭킹 행 만들기
 * 1. 순위·무호·점수·순위 변동·이번 주 순공(시간) 배열을 객체로 변환
 * 2. 누적 내공으로 경지와 단계 라벨 계산
 * 3. 내 행 표시, 앞 행과 순위가 끊기면 gap 표시
 */
function toRows(rows, totalOf) {
  return rows.map(([rank, nickname, score, change, weekHours], index) => {
    const stage = growthStage(totalOf(nickname, score))
    return {
      rank,
      nickname,
      score,
      change,
      weekHours,
      realm: stage.realm.name,
      stage: stage.label,
      me: nickname === MY_NICKNAME,
      gap: index > 0 && rows[index - 1][0] !== rank - 1,
    }
  })
}

export const RANKINGS = {
  total: {
    label: '누적 내공',
    unit: '내공',
    rows: toRows(TOTAL_ROWS, (_, score) => score),
  },
  week: {
    label: '이번 주 내공',
    unit: '이번 주 내공',
    rows: toRows(WEEK_ROWS, (nickname) => TOTAL_POWER[nickname] ?? 0),
  },
}

/** 상위 백분율 (1위 → 상위 1%) */
export function topPercent(rank, total = SECT_MEMBERS) {
  return Math.max(1, Math.ceil((rank / total) * 100))
}
