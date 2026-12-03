// 폐관 수련·운기 조식의 수련 환경(장소, 배경음, 풍경 시간, 일주향) 기본값이에요. (시안 training-setup.js)
export const PLACES_BY_MODE = {
  prepare: ['cave', 'chamber', 'waterfall'],
  breathing: ['plum', 'yard', 'pavilion'],
}

export const PLACE_NAMES = {
  plum: '매화 처마',
  yard: '화산 연무장',
  cave: '폐관 동굴',
  chamber: '은거 석실',
  waterfall: '폭포 석굴',
  pavilion: '화산 운해정',
}

// 시안 index.html의 장소 순서예요.
export const PLACE_ORDER = ['plum', 'yard', 'cave', 'chamber', 'waterfall', 'pavilion']

export const SOUNDS = ['없음', '빗소리', '바람 소리']

export const SKY_TIMES = [
  { value: 'cycle', label: '하루 풍경 순환' },
  { value: 'clock', label: '실제 시각에 맞춤' },
  { value: 'target', label: '집중 시간에 맞춤' },
]

export const DURATION_PRESETS = [25, 50, 60]

/** kind: 'prepare'(폐관 수련) | 'breathing'(운기 조식) */
export function resolveEnvironment(settings, kind, overrides) {
  const selected = {
    place: kind === 'breathing' ? 'plum' : 'cave',
    sound: '빗소리',
    volume: 35,
    skyTime: 'cycle',
    incense: true,
    ...settings.environment,
    ...settings.trainingSetup?.[kind]?.environment,
    ...overrides,
  }
  if (!PLACES_BY_MODE[kind].includes(selected.place)) {
    selected.place = kind === 'breathing' ? 'pavilion' : 'cave'
  }
  return selected
}

/** 1~180분 정수만 집중 시간으로 받아요. */
export function validMinutes(value) {
  const minutes = Number(value)
  return Number.isInteger(minutes) && minutes >= 1 && minutes <= 180 ? minutes : null
}
