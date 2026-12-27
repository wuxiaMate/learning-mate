// API 오류 → 화면 안내 문구 변환
// - 문구는 서버 error.code로 선택, 서버 error.message는 사용 안 함
// - 응답 자체가 없음(네트워크 오류)·500·모르는 코드 → 공통 재시도 문구

export const RETRY_MESSAGE = '잠시 후 다시 시도해 주세요.'

// 서버 ErrorCode → 안내 문구 (서버에 코드 추가 시 함께 추가)
const MESSAGES = {
  UNSUPPORTED_PROVIDER: '지원하지 않는 로그인 제공자예요.',
  INVALID_OAUTH_STATE: '로그인을 처음부터 다시 시도해 주세요.',
  WITHDRAWAL_ACCOUNT_MISMATCH:
    '탈퇴하려는 계정과 일치하지 않아요. 같은 소셜 계정으로 다시 시도해 주세요.',
  UNLINK_FAILED: '소셜 연결을 해제하지 못해 탈퇴가 중단됐어요. 다시 시도해 주세요.',
  OAUTH_FAILED: '소셜 로그인에 실패했어요. 처음부터 다시 시도해 주세요.',
  OAUTH_PROVIDER_ERROR: '소셜 로그인 제공자에 연결할 수 없어요.',
  OAUTH_NOT_CONFIGURED: '이 소셜 로그인을 아직 사용할 수 없어요.',
  SIGNUP_SESSION_EXPIRED: '가입 시간이 만료됐어요. 로그인부터 다시 해 주세요.',
  SOCIAL_ACCOUNT_ALREADY_LINKED: '이미 가입된 계정이에요. 다시 로그인해 주세요.',
  RECOVERY_SESSION_EXPIRED: '복구할 수 있는 시간이 지났어요. 로그인부터 다시 해 주세요.',
  TERMS_AGREEMENT_REQUIRED: '약관 동의부터 해 주세요.',
  REQUIRED_TERMS_NOT_AGREED: '필수 항목에 모두 동의해 주세요.',
  TERMS_VERSION_OUTDATED: '약관이 바뀌었어요. 바뀐 내용을 확인하고 다시 동의해 주세요.',
  VALIDATION_FAILED: '입력값을 확인해 주세요.',
  UNAUTHENTICATED: '로그인이 필요해요.',
  NICKNAME_TAKEN: '이미 쓰고 있는 무호예요. 다른 무호를 골라 주세요.',
  USER_NOT_FOUND: '사용자를 찾을 수 없어요.',
  SUBJECT_NOT_FOUND: '과목을 찾을 수 없어요.',
  SUBJECT_NAME_TAKEN: '같은 이름의 과목이 있어요.',
  ROOM_HOST_TRANSFER_REQUIRED: '방을 그만두려면 먼저 다른 멤버에게 방장을 넘겨 주세요.',
  ROOM_HOST_REQUIRED: '방장만 할 수 있어요.',
  ROOM_MEMBER_NOT_FOUND: '방 멤버를 찾을 수 없어요.',
  ROOM_CLOSED: '이미 닫힌 수련방이에요.',
  ROOM_CAPACITY_BELOW_MEMBERS: '현재 멤버 수보다 정원을 줄일 수 없어요.',
  ROOM_FULL: '방 정원이 모두 찼어요.',
  ROOM_ALREADY_PRESENT: '입장 상태를 확인하지 못했어요. 방을 다시 열어 주세요.',
  ROOM_NICKNAME_INVALID: '닉네임은 2~12자로 방 규칙에 맞게 적어 주세요.',
  ROOM_NICKNAME_TAKEN: '이 방에 같은 닉네임이 있어요.',
  ROOM_PASSWORD_MISMATCH: '비밀번호가 맞지 않아요.',
  ROOM_PASSWORD_LIMIT: '1분 뒤에 비밀번호를 다시 입력해 주세요.',
  ROOM_VIDEO_CONSENT_REQUIRED: '이 방에서 카메라 영상 공유에 동의해 주세요.',
  TOO_MANY_REQUESTS: '잠시 뒤에 다시 물어봐 주세요.',
  SESSION_ALREADY_ACTIVE: '이미 진행 중인 수련이 있어요.',
  SESSION_ALREADY_ENDED: '이미 끝난 수련이에요.',
  INVALID_EVENT_TIME: '수련 이벤트 시각을 확인해 주세요.',
  APPEARANCE_LOCKED: '아직 오르지 못한 경지의 외형이에요.',
  QUEST_NOT_COMPLETED: '아직 퀘스트를 다 채우지 못했어요',
  QUEST_EXPIRED: '퀘스트 기간이나 목록이 바뀌었어요. 다시 확인해 주세요.',
  QUEST_NOT_SELECTED: '선정된 퀘스트가 아니에요.',
  SESSION_NOT_FOUND: '수련을 찾을 수 없어요.',
  SESSION_ON_OTHER_DEVICE: '다른 기기에서 수련 중이에요.',
  SUBJECT_LIMIT: '과목이 너무 많아요.',
  PUBLIC_DATA_UNAVAILABLE: '시험 일정을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.',
  EXAM_NOT_FOUND: '시험을 찾을 수 없어요.',
  EVENT_NOT_FOUND: '일정을 찾을 수 없어요. 이미 삭제됐을 수 있어요.',
  PLAN_NOT_FOUND: '계획을 찾을 수 없어요.',
  PLAN_SERIES_NOT_FOUND: '반복 계획을 찾을 수 없어요.',
  PLAN_OVERLAP: '이 시간에 다른 계획이 있어요.',
  PLAN_OCCURRENCE_PROTECTED: '지난 반복 계획이나 이미 수련한 계획은 삭제할 수 없어요.',
  STUDY_SLOTS_PASSED: '고른 시간이 모두 지났거나 시험일 이후예요. 다른 시간을 골라 주세요.',
  STUDY_PDF_FAILED: 'PDF를 만들지 못했어요. 잠시 후 다시 시도해 주세요.',
  STUDY_AGENT_LIMIT: '오늘 학습 에이전트 요청을 모두 썼어요. 내일 다시 시도해 주세요.',
  NOT_FOUND: '찾을 수 없는 주소예요.',
  METHOD_NOT_ALLOWED: '지원하지 않는 요청이에요.',
  CONCURRENT_MODIFICATION: '다른 곳에서 바뀌었어요. 새로 불러온 뒤 다시 시도해 주세요.',
  INTERNAL_ERROR: RETRY_MESSAGE,
}

// 응답 없음 표시용 코드 (서버 코드와 겹치지 않는 이름)
export const NETWORK_ERROR = 'NETWORK_ERROR'

// axios 오류에서 서버 error.code 추출
// - 응답 없음(서버 꺼짐, 연결 끊김, 타임아웃) → NETWORK_ERROR
// - 응답은 있으나 공통 형식이 아님 → null
export function errorCode(error) {
  if (!error?.response) return NETWORK_ERROR
  return error.response.data?.error?.code ?? null
}

// 화면에 띄울 안내 문구
// - fallback: 네트워크 오류·모르는 코드일 때 대신 쓸 문구 (화면별 안내가 필요할 때)
export function errorMessage(error, fallback = RETRY_MESSAGE) {
  const code = errorCode(error)
  if (code === NETWORK_ERROR) return fallback
  return messageFor(code, fallback)
}

// 오류 코드 → 안내 문구 (서버 응답 없이 화면이 같은 문구를 쓸 때, 예: 확인 결과가 이미 쓰는 무호)
export function messageFor(code, fallback = RETRY_MESSAGE) {
  return MESSAGES[code] ?? fallback
}
