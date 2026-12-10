/**
 * 무인 성장 단계
 * - 경지 8개(1~8), 경지마다 x.3 · x.6 · x.9 세 단계
 * - 정수 단계(다음 경지)에서 외관 변화, 중간 단계마다 새 동작 습득
 * - 경지별 필요 내공은 백엔드 Realm 값과 동일
 */
export const REALMS = [
  { code: 'SAMRYU', name: '삼류', required: 0, motions: ['포권례', '마보 서기', '검결지'] },
  { code: 'IRYU', name: '이류', required: 1_000, motions: ['기수식', '칠성보', '운기 호흡'] },
  { code: 'ILRYU', name: '일류', required: 3_000, motions: ['검화 그리기', '회선각', '낙엽 베기'] },
  {
    code: 'JEOLJEONG',
    name: '절정',
    required: 8_000,
    motions: ['검기 일섬', '허공 답보', '매화 낙화'],
  },
  {
    code: 'CHOJEOLJEONG',
    name: '초절정',
    required: 15_000,
    motions: ['검강 세우기', '이형환위', '분광검'],
  },
  {
    code: 'HWAGYEONG',
    name: '화경',
    required: 30_000,
    motions: ['반박귀진', '무형검', '운해 좌선'],
  },
  {
    code: 'HYEONGYEONG',
    name: '현경',
    required: 50_000,
    motions: ['천검합일', '허실 전환', '만화귀종'],
  },
  {
    code: 'SAENGSAGYEONG',
    name: '생사경',
    required: 80_000,
    motions: ['심검', '등선 좌선', '매화 만개'],
  },
]

// 경지 안에서 단계가 오르는 지점 (경지 구간 대비 비율)
export const STEP_RATIOS = [0.3, 0.6, 0.9]

// 동작별 움직임 종류 (CSS 애니메이션 이름)
export const MOTION_KINDS = ['bow', 'stance', 'sway']

// 마지막 경지의 구간 길이
const LAST_SPAN = 40_000

function realmSpan(index) {
  const next = REALMS[index + 1]
  return next ? next.required - REALMS[index].required : LAST_SPAN
}

/**
 * 경지 안 단계에 필요한 누적 내공
 * 1. 경지 시작 내공에 구간 비율만큼 더함
 * 2. 단계 0이면 경지 시작 내공
 */
export function stepPower(index, step) {
  if (step === 0) return REALMS[index].required
  return REALMS[index].required + Math.round(realmSpan(index) * STEP_RATIOS[step - 1])
}

export function stageLabel(index, step) {
  return step === 0 ? String(index + 1) : `${index + 1}.${step * 3}`
}

/**
 * 누적 내공으로 현재 성장 단계 계산
 * 1. 도달한 가장 높은 경지 선택
 * 2. 경지 안에서 도달한 단계(0~3) 계산
 * 3. 다음 단계 라벨·필요 내공과 다음 경지(외관 변화) 정보 반환
 */
export function growthStage(power) {
  let index = 0
  REALMS.forEach((realm, position) => {
    if (power >= realm.required) index = position
  })
  let step = 0
  for (let candidate = 1; candidate <= 3; candidate++) {
    if (power >= stepPower(index, candidate)) step = candidate
  }
  const realm = REALMS[index]
  const nextRealm = REALMS[index + 1] ?? null
  const next =
    step < 3
      ? {
          index,
          step: step + 1,
          label: stageLabel(index, step + 1),
          at: stepPower(index, step + 1),
        }
      : nextRealm
        ? { index: index + 1, step: 0, label: stageLabel(index + 1, 0), at: nextRealm.required }
        : null
  return {
    index,
    step,
    level: index + 1,
    value: index + 1 + step * 0.3,
    label: stageLabel(index, step),
    realm,
    nextRealm,
    next,
    power,
  }
}

/**
 * 경지별 익힌 동작 목록
 * 1. 단계마다 동작 이름, 필요 단계와 내공, 움직임 종류 구성
 * 2. 현재 단계 이상이면 습득 처리
 */
export function realmMotions(stage, index = stage.index) {
  return REALMS[index].motions.map((name, position) => {
    const step = position + 1
    return {
      name,
      label: stageLabel(index, step),
      at: stepPower(index, step),
      kind: MOTION_KINDS[position],
      learned: index < stage.index || (index === stage.index && stage.step >= step),
    }
  })
}

// TODO(API 연결): 무인 성장 API가 생기면 내공을 받아 옴. 지금은 시안 값
export const SAMPLE_GROWTH = { sect: '화산문파', power: 680 }
