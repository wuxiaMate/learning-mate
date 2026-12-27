// 입력 길이 한도 (백엔드 InputLimits와 같은 값)
// - 값 변경 시 백엔드 InputLimits·DB 컬럼도 함께 변경
// - input maxlength는 UTF-16 단위라 이모지는 2자로 계산 (서버보다 약간 엄격, 넘치는 일은 없음)

export const NICKNAME_MIN = 2
export const NICKNAME_MAX = 12
export const SUBJECT_NAME_MAX = 40
export const EXAM_NAME_MAX = 40
export const PLAN_TITLE_MAX = 100
export const EVENT_TITLE_MAX = 100
export const SESSION_TITLE_MAX = 100
export const ROOM_NAME_MAX = 40

/** 앞뒤 공백을 제거한 무호가 코드 포인트 기준 2~12자면 반환 */
export function validNickname(raw) {
  const value = raw.trim()
  const length = Array.from(value).length
  return length >= NICKNAME_MIN && length <= NICKNAME_MAX ? value : null
}
