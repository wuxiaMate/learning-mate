# records.js

[records.js](../../../frontend/src/lib/records.js)

records에서 수련록 통합 검증을 처리한다.

변경된 구현을 아래에 표시했다.

```javascript
    endedAt: row.endedAt,
    duration: row.focusSeconds * 1000,
    target: row.targetSeconds == null ? null : row.targetSeconds * 1000,
    focusRate: row.focusRate,
    ...(row.reward == null ? {} : { reward: row.reward, penalized: row.penalized }),
    awaySeconds: row.awaySeconds,
    unknownSeconds: row.unknownSeconds,
    pausedSeconds: row.pausedSeconds,
    endReason: row.endReason,
```

```javascript

/** 이벤트 사이 구간이 하나라도 있으면 수련 구간 띠를 그릴 수 있어요. */
export function hasTimeline(events) {
  for (const [index, event] of events.slice(0, -1).entries()) {
    if (event.label === '목표 달성') continue
    if (events[index + 1].time - event.time > 0) return true
  }
  return false
}
```
