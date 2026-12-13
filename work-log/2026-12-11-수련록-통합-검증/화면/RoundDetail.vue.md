# RoundDetail.vue

[RoundDetail.vue](../../../frontend/src/components/panels/RoundDetail.vue)

RoundDetail에서 수련록 통합 검증을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
  ]
})

const events = computed(() => recordEvents(props.record))
const endReason = computed(
  () =>
    ({
      PAUSE_TIMEOUT: '일시정지 1시간 초과',
      CONNECTION_LOST: '연결 끊김 1시간 초과',
    })[props.record?.endReason],
)
const isServerRecord = computed(() => Array.isArray(props.record?.segments))
const stateTotals = computed(() => [
  ['집중', props.record.duration],
  ['자리 비움', props.record.awaySeconds * 1000],
```

```vue
])
const eventRows = computed(() => {
  const clock = clockFormatter(SERVICE_TIME_ZONE, true)
  return events.value.map((event, position) => {
    const duration =
      event.duration ??
      (event.label === '목표 달성'
        ? 0
        : (events.value[position + 1]?.time ?? event.time) - event.time)
    return {
      key: position,
      time: clock.format(event.time),
      iso: new Date(event.time).toISOString(),
```

```vue
    <p v-if="endReason" class="hint" role="status">자동 종료 · {{ endReason }}</p>
    <section v-if="isServerRecord || hasTimeline(events)" class="record-detail-section">
      <h4>수련 구간</h4>
      <RecordTimeline :events="events" :server-segments="record.segments" />
      <dl v-if="isServerRecord" class="overview-totals record-state-totals">
        <div v-for="[label, value] in stateTotals" :key="label">
          <dt>{{ label }}</dt>
          <dd>{{ formatDuration(value) }}</dd>
        </div>
```
