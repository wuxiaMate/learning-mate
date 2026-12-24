// 경지 코드와 같은 파일명을 사용해 세부 단계가 바뀌어도 같은 외형을 유지한다.
export function realmImage(realm) {
  return new URL(`../assets/images/characters/${realm.code.toLowerCase()}.webp`, import.meta.url)
    .href
}

// 경지별 기본 자세(idle)와 동작(attack)의 투명 영상, 영상이 막힐 때 쓰는 움직이는 그림
export function realmClip(realm, kind) {
  const code = realm.code.toLowerCase()
  return {
    film: new URL(`../assets/images/characters/motion/${code}/${kind}.webm`, import.meta.url).href,
    picture: new URL(`../assets/images/characters/motion/${code}/${kind}.webp`, import.meta.url)
      .href,
  }
}

/**
 * 무인 성장 단계
 * - 경지 8개, 경지마다 구간을 3등분한 하수 · 중수 · 고수 세 단계
 * - 다음 경지에 오르면 외관 변화, 경지마다 중수가 되면 그 경지의 동작 습득
 * - 경지별 필요 내공과 세부 단계 경계는 백엔드 Realm·RealmTier 값과 동일
 */
export const REALMS = [
  { code: 'SAMRYU', name: '삼류', required: 0, motion: '검결지' },
  { code: 'IRYU', name: '이류', required: 1_000, motion: '기수식' },
  { code: 'ILRYU', name: '일류', required: 3_000, motion: '검화 그리기' },
  { code: 'JEOLJEONG', name: '절정', required: 8_000, motion: '검기 일섬' },
  { code: 'CHOJEOLJEONG', name: '초절정', required: 15_000, motion: '분광검' },
  { code: 'HWAGYEONG', name: '화경', required: 30_000, motion: '무형검' },
  { code: 'HYEONGYEONG', name: '현경', required: 50_000, motion: '천검합일' },
  { code: 'SAENGSAGYEONG', name: '생사경', required: 80_000, motion: '심검' },
]

// 경지 안 세부 단계 (백엔드 RealmTier와 같은 코드)
export const TIERS = [
  { code: 'HASU', name: '하수' },
  { code: 'JUNGSU', name: '중수' },
  { code: 'GOSU', name: '고수' },
]

// 동작을 익히는 세부 단계 (중수)
const MOTION_TIER = 1

// 마지막 경지의 구간 길이
const LAST_SPAN = 40_000

function realmSpan(index) {
  const next = REALMS[index + 1]
  return next ? next.required - REALMS[index].required : LAST_SPAN
}

/**
 * 경지 안 세부 단계에 필요한 누적 내공
 * 1. 경지 시작 내공에 구간의 (단계/3)만큼 올림해 더함
 * 2. 하수(0)면 경지 시작 내공
 */
export function tierPower(index, tier) {
  return REALMS[index].required + Math.ceil((realmSpan(index) * tier) / TIERS.length)
}

export function tierName(tier) {
  return TIERS[tier].name
}

/**
 * 누적 내공으로 현재 성장 단계 계산
 * 1. 도달한 가장 높은 경지 선택
 * 2. 경지 안에서 도달한 세부 단계(하수 0 · 중수 1 · 고수 2) 계산
 * 3. 다음 세부 단계 이름·필요 내공 반환, 고수면 다음 경지 하수, 최종 경지 고수면 없음
 */
export function growthStage(power) {
  let index = 0
  REALMS.forEach((realm, position) => {
    if (power >= realm.required) index = position
  })
  let tier = 0
  TIERS.forEach((_, candidate) => {
    if (power >= tierPower(index, candidate)) tier = candidate
  })
  const realm = REALMS[index]
  const nextRealm = REALMS[index + 1] ?? null
  const last = tier === TIERS.length - 1
  const next = !last
    ? { index, tier: tier + 1, label: tierName(tier + 1), at: tierPower(index, tier + 1) }
    : nextRealm
      ? { index: index + 1, tier: 0, label: tierName(0), at: nextRealm.required }
      : null
  return { index, tier, label: tierName(tier), realm, nextRealm, next, power }
}

/**
 * 화면에 보여 줄 인물 외형 단계
 * 1. 고른 외형이 없거나 현재 경지보다 높으면 현재 단계 그대로 사용
 * 2. 이전 경지의 외형이면 그 경지의 고수로 취급해 동작까지 모두 익힌 상태로 반환
 */
export function appearanceStage(stage, code) {
  const index = REALMS.findIndex((realm) => realm.code === code)
  if (index < 0 || index >= stage.index) return stage
  return { index, tier: TIERS.length - 1, realm: REALMS[index] }
}

/**
 * 현재 경지의 동작
 * 1. 동작 이름과 익히는 단계, 필요 내공, 영상 구성
 * 2. 현재 경지에서 중수 이상이면 습득 처리, 다음 경지에 오르면 그 경지의 중수까지 다시 잠금
 */
export function realmMotion(stage) {
  return {
    name: stage.realm.motion,
    label: tierName(MOTION_TIER),
    at: tierPower(stage.index, MOTION_TIER),
    learned: stage.tier >= MOTION_TIER,
    clip: realmClip(stage.realm, 'attack'),
  }
}
