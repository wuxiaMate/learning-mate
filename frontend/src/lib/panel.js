// 두루마리 안의 화면들이 공통으로 받는 값이에요. (yard.openPanel의 options)
export const PANEL_PROPS = {
  name: { type: String, default: '' },
  // 방 id, 과목 위치, 예시 장면 번호
  itemKey: { type: [String, Number], default: undefined },
  // 계획 ID 또는 일정 화면에서 조회한 계획 정보
  plan: { type: [String, Object], default: undefined },
  recordDate: { type: String, default: undefined },
  // 수련록 기록의 위치
  record: { type: [String, Number], default: undefined },
  // 어느 화면에서 왔는지 (records, record-search, session-finish …)
  origin: { type: String, default: undefined },
}
