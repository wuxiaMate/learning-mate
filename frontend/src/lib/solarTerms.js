/**
 * 24절기 판별
 * - 태양 겉보기 황경이 15°의 배수를 지나는 날을 절기로 판정
 * - 저정밀 태양 위치식 사용 (오차 약 15분, 자정 경계 외에는 날짜 일치)
 * - 공공데이터 한국천문연구원 특일 정보(24절기) 연동 전까지 쓰는 계산값
 */
export const SOLAR_TERMS = [
  '춘분',
  '청명',
  '곡우',
  '입하',
  '소만',
  '망종',
  '하지',
  '소서',
  '대서',
  '입추',
  '처서',
  '백로',
  '추분',
  '한로',
  '상강',
  '입동',
  '소설',
  '대설',
  '동지',
  '소한',
  '대한',
  '입춘',
  '우수',
  '경칩',
]

const DAY = 86_400_000
const RAD = Math.PI / 180

/**
 * 시각의 태양 겉보기 황경(도)
 * 1. 율리우스일에서 J2000 기준 경과일 계산
 * 2. 평균 황경과 평균 근점이각으로 중심차 보정
 * 3. 0~360° 범위로 정규화
 */
export function solarLongitude(time) {
  const n = time / DAY + 2440587.5 - 2451545
  const mean = 280.46 + 0.9856474 * n
  const anomaly = (357.528 + 0.9856003 * n) * RAD
  const longitude = mean + 1.915 * Math.sin(anomaly) + 0.02 * Math.sin(2 * anomaly)
  return ((longitude % 360) + 360) % 360
}

/**
 * 한국 날짜(YYYY-MM-DD)에 든 절기 이름
 * 1. 그날 0시와 다음 날 0시(KST)의 황경 계산
 * 2. 하루 사이 15° 경계를 넘으면 해당 절기 반환
 * 3. 넘지 않으면 null
 */
export function solarTermOn(day) {
  const start = Date.parse(day + 'T00:00:00+09:00')
  const from = solarLongitude(start)
  let to = solarLongitude(start + DAY)
  if (to < from) to += 360
  const boundary = Math.ceil(from / 15) * 15
  if (boundary > to || boundary === from) return null
  return SOLAR_TERMS[(boundary / 15) % 24]
}

// 절기 날 쌓는 내공 배수
export const SOLAR_TERM_BONUS = 1.5
