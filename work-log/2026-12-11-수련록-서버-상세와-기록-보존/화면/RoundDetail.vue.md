# RoundDetail.vue

[RoundDetail.vue](../../../frontend/src/components/panels/RoundDetail.vue)

RoundDetail에서 수련록 서버 상세와 기록 보존을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
  ]
})

const events = computed(() => recordEvents(props.record))
const endReason = computed(() => ({
  PAUSE_TIMEOUT: '일시정지 1시간 초과',
  CONNECTION_LOST: '연결 끊김 1시간 초과',
})[props.record?.endReason])
const isServerRecord = computed(() => Array.isArray(props.record?.segments))
const stateTotals = computed(() => [
  ['집중', props.record.duration],
  ['자리 비움', props.record.awaySeconds * 1000],
  ['판정 불가', props.record.unknownSeconds * 1000],
  ['일시정지', props.record.pausedSeconds * 1000],
])
const eventRows = computed(() => {
  const clock = clockFormatter(SERVICE_TIME_ZONE, true)
  return events.value.map((event, position) => {
    const duration = event.duration ?? (event.label === '목표 달성'
      ? 0
      : (events.value[position + 1]?.time ?? event.time) - event.time)
    return {
      key: position,
      time: clock.format(event.time),
      iso: new Date(event.time).toISOString(),
      label: event.label,
      state: event.state,
      duration: duration <= 0 ? '—' : duration < 1000 ? '1초 미만' : formatDuration(duration),
    }
  })
})
```

```vue
  <p v-if="!record" class="journal-empty">수련 기록을 찾을 수 없어요.</p>
  <template v-else>
    <div class="record-detail-heading">
      <div>
        <h3>{{ record.roundNo ? '제 ' + record.roundNo + '회 수련 · ' : '' }}{{ record.name }}</h3>
        <p class="record-inspect-meta">
          <time :datetime="new Date(record.startedAt).toISOString()">{{ started }}</time>
          <span v-for="label in labels" :key="label">{{ label }}</span>
        </p>
```

```vue
        <dt>{{ label }}</dt>
        <dd>{{ value }}</dd>
      </div>
    </dl>
    <p v-if="endReason" class="hint" role="status">자동 종료 · {{ endReason }}</p>
    <section v-if="isServerRecord || hasTimeline(events)" class="record-detail-section">
      <h4>수련 구간</h4>
      <RecordTimeline :events="events" :server-segments="record.segments" />
      <dl v-if="isServerRecord" class="overview-totals record-detail-metrics">
        <div v-for="[label, value] in stateTotals" :key="label">
          <dt>{{ label }}</dt>
          <dd>{{ formatDuration(value) }}</dd>
        </div>
      </dl>
    </section>
    <section class="record-detail-section record-events">
      <h4 id="record-event-title">이벤트 기록</h4>
      <p v-if="!events.length" class="side-note">저장된 이벤트가 없어요.</p>
```

```vue
          <tr>
            <th scope="col">시각</th>
            <th scope="col">이벤트</th>
            <th scope="col">구간 길이</th>
            <th v-if="isServerRecord" scope="col">측정 상태</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in eventRows" :key="row.key">
```

```vue
              <time :datetime="row.iso">{{ row.time }}</time>
            </td>
            <td>{{ row.label }}</td>
            <td>{{ row.duration }}</td>
            <td v-if="isServerRecord">{{ row.state }}</td>
          </tr>
        </tbody>
      </table>
    </section>
```
