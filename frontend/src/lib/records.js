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

// 카메라 AI가 아닌 이유로 멈춘 경우 (서버 EventReason)
const SYSTEM_CAUSES = {
  HIDDEN: '앱을 나감',
  OFFLINE: '인터넷 연결 끊김',
  CONNECTION_GAP: '연결 끊김',
  CAMERA_LOST: '카메라 연결 끊김',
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

/** 멈춘 이유: 1. 카메라 AI와 판정 불가 이유 2. 앱 이탈·연결 끊김 3. 이유 없는 일시정지는 직접 멈춘 것, 멈춘 이벤트가 아니면 null */
function eventCause(type, reason) {
  if (type === 'AWAY') return '자리 이탈'
  if (type !== 'PAUSE' && type !== 'UNKNOWN') return null
  const cause = PAUSE_REASONS[reason] ?? UNKNOWN_REASONS[reason] ?? SYSTEM_CAUSES[reason]
  return cause ?? (type === 'PAUSE' ? '직접 일시정지' : '판정 불가')
}

/** 기기에만 저장된 기록은 이름으로 상태와 멈춘 이유를 구분 */
function localCause(label) {
  if (label === '수동 일시정지') return { state: 'PAUSED', cause: '직접 일시정지' }
  if (label.includes('일시정지'))
    return { state: 'PAUSED', cause: label.replace(/으로 일시정지$/, '') }
  if (label === '자리 이탈') return { state: 'AWAY', cause: label }
  if (label === '카메라 연결 끊김') return { state: 'UNKNOWN', cause: label }
  const unknown = /^판정 불가(?: \((.+)\))?$/.exec(label)
  if (unknown) return { state: 'UNKNOWN', cause: unknown[1] ?? '판정 불가' }
  return { state: 'FOCUS', cause: null }
}

/**
 * 수련 구간 띠에 그릴 구간 목록
 * 1. 이벤트 사이를 한 구간으로 보고, 목표 달성은 구간을 나누지 않고 시각만 표시
 * 2. 서버 구간이 있으면 상태와 경계를 서버 값으로 맞추고, 멈춘 이유는 그때의 이벤트에서 가져옴
 * 3. 상태와 이유가 같은 이웃 구간은 하나로 합침
 * @returns {{ from: number, to: number, spans: { from: number, to: number, state: string, cause: string }[], goalAt: number | null } | null} 그릴 구간이 없으면 null
 */
export function recordTimeline(events, serverSegments) {
  const marks = events.filter(({ label }) => label !== '목표 달성')
  const segments =
    serverSegments ??
    marks.slice(0, -1).map((event, index) => ({
      from: event.time,
      to: marks[index + 1].time,
      state: localCause(event.label).state,
    }))
  const spans = []
  for (const { from, to, state } of segments) {
    const edges = marks.map(({ time }) => time).filter((time) => from < time && time < to)
    const starts = [from, ...edges]
    for (const [index, start] of starts.entries()) {
      const end = starts[index + 1] ?? to
      if (end <= start) continue
      const event = marks.findLast(({ time }) => time <= start)
      const cause =
        state === 'FOCUS'
          ? STATE_LABELS.FOCUS
          : (event?.cause ?? (event && localCause(event.label).cause)) || STATE_LABELS[state]
      const previous = spans.at(-1)
      if (previous?.to === start && previous.state === state && previous.cause === cause)
        previous.to = end
      else spans.push({ from: start, to: end, state, cause })
    }
  }
  if (!spans.length) return null
  return {
    from: spans[0].from,
    to: spans.at(-1).to,
    spans,
    goalAt: events.find(({ label }) => label === '목표 달성')?.time ?? null,
  }
}

export function trainingRecordDetail(data, local) {
  const segments = data.segments.map((segment) => ({
    ...segment,
    from: Date.parse(segment.startedAt),
    to: Date.parse(segment.endedAt),
  }))
  const events = data.events.map((event) => ({
    time: Date.parse(event.occurredAt),
    label: eventLabel(event.type, event.reason),
    cause: eventCause(event.type, event.reason),
  }))
  return { ...local, ...trainingRecord(data.record), segments, events }
}

/** 저장된 이벤트 가운데 시각과 이름이 제대로 있는 것만 써요. */
export function recordEvents(record) {
  return (record?.events ?? []).filter(
    (event) => Number.isFinite(event.time) && typeof event.label === 'string',
  )
}
