// 폐관 수련·운기 조식의 수련 환경(장소, 배경음) 기본값이에요. (시안 training-setup.js)
// 수련 방식마다 정해진 풍경이에요.
const PLACES = { prepare: 'cave', breathing: 'plum' }

export const SOUNDS = ['없음', '빗소리', '바람 소리']

/** kind: 'prepare'(폐관 수련) | 'breathing'(운기 조식) */
export function resolveEnvironment(settings, kind, overrides) {
  return {
    sound: '빗소리',
    volume: 35,
    ...settings.environment,
    ...settings.trainingSetup?.[kind]?.environment,
    place: PLACES[kind],
    ...overrides,
  }
}

/** 1~180분 정수만 집중 시간으로 받아요. */
export function validMinutes(value) {
  const minutes = Number(value)
  return Number.isInteger(minutes) && minutes >= 1 && minutes <= 180 ? minutes : null
}
