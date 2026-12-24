// 수련록 화면에서 함께 쓰는 작은 계산이에요.

export function trainingRecord(row) {
  return {
    sessionId: row.id,
    roundNo: row.roundNo,
    name: row.title,
    note: row.note,
    kind: row.kind,
    subject: row.subjectName ?? '',
    subjectId: row.subjectId,
    exam: row.examId ?? '',
    examName: row.examName,
    startedAt: Date.parse(row.startedAt),
    endedAt: row.endedAt,
    duration: row.focusSeconds * 1000,
    target: row.targetSeconds == null ? null : row.targetSeconds * 1000,
    focusRate: row.focusRate,
    ...(row.reward == null
      ? {}
      : {
          reward: row.reward,
          penalized: row.penalized,
          goalReached: row.goalReached,
          solarTerm: row.solarTerm,
        }),
    awaySeconds: row.awaySeconds,
    unknownSeconds: row.unknownSeconds,
    pausedSeconds: row.pausedSeconds,
    endReason: row.endReason,
    status: 'ENDED',
  }
}

export const STATE_LABELS = {
  FOCUS: '집중',
  AWAY: '자리 비움',
  UNKNOWN: '판정 불가',
  PAUSED: '일시정지',
}

// 카메라 AI가 일시정지한 이유
export const PAUSE_REASONS = {
  PHONE_USE: '휴대폰 사용',
  HEAD_DOWN: '엎드림',
  EYES_CLOSED: '눈 감음',
  FACE_HIDDEN: '얼굴 안 보임',
}

// 카메라로 집중 여부를 알 수 없는 이유
export const UNKNOWN_REASONS = {
  LOW_LIGHT: '화면이 어두움',
  OCCLUDED: '카메라가 가려짐',
  OTHER: '화면을 읽지 못함',
}

const EVENT_LABELS = {
  START: '수련 시작',
  FOCUS: '수련 재개',
  AWAY: '자리 이탈',
  UNKNOWN: '판정 불가',
  PAUSE: '일시정지',
  GOAL_REACHED: '목표 달성',
  END: '수련 종료',
}

export function eventLabel(type, reason) {
  if (type === 'PAUSE' && reason in PAUSE_REASONS) return PAUSE_REASONS[reason] + '으로 일시정지'
  if (type === 'UNKNOWN' && reason in UNKNOWN_REASONS)
    return `판정 불가 (${UNKNOWN_REASONS[reason]})`
  return EVENT_LABELS[type] ?? type
}

export function trainingRecordDetail(data, local) {
  const segments = data.segments.map((segment) => ({
    ...segment,
    from: Date.parse(segment.startedAt),
    to: Date.parse(segment.endedAt),
  }))
  const events = data.events.map((event, index) => {
    const time = Date.parse(event.occurredAt)
    const after = Date.parse(data.events[index + 1]?.occurredAt)
    const state = segments.find(({ from, to }) => from <= time && time < to)?.state
    return {
      time,
      label: eventLabel(event.type, event.reason),
      state: STATE_LABELS[state] ?? '—',
      duration: event.type === 'GOAL_REACHED' || !Number.isFinite(after) ? 0 : after - time,
    }
  })
  return { ...local, ...trainingRecord(data.record), segments, events }
}

/** 저장된 이벤트 가운데 시각과 이름이 제대로 있는 것만 써요. */
export function recordEvents(record) {
  return (record?.events ?? []).filter(
    (event) => Number.isFinite(event.time) && typeof event.label === 'string',
  )
}

/** 이벤트 사이 구간이 하나라도 있으면 수련 구간 띠를 그릴 수 있어요. */
export function hasTimeline(events) {
  for (const [index, event] of events.slice(0, -1).entries()) {
    if (event.label === '목표 달성') continue
    if (events[index + 1].time - event.time > 0) return true
  }
  return false
}
