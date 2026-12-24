<script setup>
// 한 회차에서 실제 이벤트가 저장된 구간을 집중·자리 비움·판정 불가·일시정지 띠로 그려요.
import { computed } from 'vue'
import { formatDuration } from '@/lib/dates'
import { STATE_LABELS } from '@/lib/records'

const props = defineProps({
  events: { type: Array, required: true },
  serverSegments: { type: Array, default: undefined },
})

// 서버 구간이 없으면 이벤트 이름으로 그 뒤 구간의 상태를 정해요.
function stateAfter(label) {
  if (label.includes('일시정지')) return 'PAUSED'
  if (label === '자리 이탈') return 'AWAY'
  return label.startsWith('판정 불가') || label === '카메라 연결 끊김' ? 'UNKNOWN' : 'FOCUS'
}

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
    const state = stateAfter(event.label)
    const name = STATE_LABELS[state]
    list.push({
      duration,
      state,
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
      <span
        v-for="key in legend"
        :key="key"
        :class="{
          paused: key === STATE_LABELS.PAUSED,
          away: key === STATE_LABELS.AWAY,
          unknown: key === STATE_LABELS.UNKNOWN,
        }"
        >{{ key }}</span
      >
    </div>
  </div>
</template>

<style scoped>
/* 일시정지도 자리 비움처럼 집중률에서 빠지므로 같은 색으로 보여 줘요. */
.record-segment-paused,
.record-segment-away,
.record-legend .paused::before,
.record-legend .away::before {
  background: #ba6457;
}
.record-segment-unknown,
.record-legend .unknown::before {
  background: #88817b;
}
</style>
