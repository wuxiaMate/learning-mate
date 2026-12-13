# records.js

[records.js](../../../frontend/src/lib/records.js)

records에서 수련록 서버 상세와 기록 보존을 처리한다.

변경된 구현을 아래에 표시했다.

```javascript
    status: 'ENDED',
  }
}

export const STATE_LABELS = {
  FOCUS: '집중',
  AWAY: '자리 비움',
  UNKNOWN: '판정 불가',
  PAUSED: '일시정지',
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
      label: EVENT_LABELS[event.type] ?? event.type,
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
```
