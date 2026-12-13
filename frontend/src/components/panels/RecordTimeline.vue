<script setup>
// 한 회차에서 실제 이벤트가 저장된 구간을 집중·일시정지 띠로 그려요.
import { computed } from 'vue'
import { formatDuration } from '@/lib/dates'
import { STATE_LABELS } from '@/lib/records'

const props = defineProps({
  events: { type: Array, required: true },
  serverSegments: { type: Array, default: undefined },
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
    list.push({
      duration,
      state: paused ? 'PAUSED' : 'FOCUS',
      name,
      label: name + ' ' + (duration < 1000 ? '1초 미만' : formatDuration(duration)),
    })
  }
  return list
})

const legend = computed(() => [...new Set(segments.value.map(({ name }) => name))])
</script>

<template>
  <div v-if="segments.length" class="record-timeline">
    <div
      class="record-segments"
      role="img"
      :aria-label="'수련 구간. ' + segments.map((segment) => segment.label).join(', ')"
    >
      <span
        v-for="(segment, index) in segments"
        :key="index"
        :class="{
          'record-segment-paused': segment.state === 'PAUSED',
          'record-segment-focused': segment.state === 'FOCUS',
          'record-segment-away': segment.state === 'AWAY',
          'record-segment-unknown': segment.state === 'UNKNOWN',
        }"
        :style="{ flexGrow: segment.duration }"
        :title="segment.label"
      ></span>
    </div>
    <div class="record-legend">
      <span v-for="key in legend" :key="key" :class="{ paused: key === '일시정지' }">{{
        key
      }}</span>
    </div>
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
