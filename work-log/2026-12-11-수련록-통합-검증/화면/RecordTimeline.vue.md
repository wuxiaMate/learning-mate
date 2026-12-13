# RecordTimeline.vue

[RecordTimeline.vue](../../../frontend/src/components/panels/RecordTimeline.vue)

RecordTimeline에서 수련록 통합 검증을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
})

const segments = computed(() => {
  if (props.serverSegments) {
    return props.serverSegments
      .filter(({ seconds }) => seconds > 0)
      .map(({ state, seconds }) => ({
        duration: seconds * 1000,
        state,
        name: STATE_LABELS[state],
        label: STATE_LABELS[state] + ' ' + formatDuration(seconds * 1000),
      }))
  }
  const list = []
  for (const [index, event] of props.events.slice(0, -1).entries()) {
    if (event.label === '목표 달성') continue
    const duration = props.events[index + 1].time - event.time
    if (duration <= 0) continue
    const paused = event.label.includes('일시정지')
    const name = paused ? '일시정지' : '집중'
```

```vue
  </div>
</template>

<style scoped>
.record-segment-away {
  background: #ba6457;
}
.record-segment-unknown {
  background: #88817b;
}
</style>
```
