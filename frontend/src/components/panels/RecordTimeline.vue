<script setup>
// 한 회차의 집중·자리 비움·판정 불가·일시정지 구간 띠. 누르거나 누른 채 옆으로 밀면 그때 멈춘 이유를 보여 준다.
import { computed, ref, watch } from 'vue'
import { SERVICE_TIME_ZONE, clockFormatter, formatDuration } from '@/lib/dates'
import { STATE_LABELS, recordTimeline } from '@/lib/records'

const SNAP_PX = 12

const props = defineProps({
  events: { type: Array, required: true },
  serverSegments: { type: Array, default: undefined },
})

const clock = clockFormatter(SERVICE_TIME_ZONE, true)
const bar = ref(null)
const selected = ref(null)

const timeline = computed(() => recordTimeline(props.events, props.serverSegments))
const legend = computed(() => [...new Set(timeline.value.spans.map(({ state }) => state))])

// 고를 수 있는 항목: 구간과 목표 달성 시각을 시간 순서로 나열
const items = computed(() => {
  if (!timeline.value) return []
  const { spans, goalAt } = timeline.value
  const goal =
    goalAt === null ? [] : [{ from: goalAt, to: goalAt, state: 'GOAL', cause: '목표 달성' }]
  return [...spans, ...goal].sort((a, b) => a.from - b.from || a.to - b.to)
})
const current = computed(() => items.value[selected.value] ?? null)

const detail = computed(() => {
  if (!current.value) return ''
  const { from, to } = current.value
  if (from === to) return clock.format(from)
  const length = to - from < 1000 ? '1초 미만' : formatDuration(to - from)
  return `${clock.format(from)} ~ ${clock.format(to)} · ${length}`
})

watch(items, () => (selected.value = null))

/** 띠의 왼쪽 끝부터의 위치(%) */
function offset(time) {
  const { from, to } = timeline.value
  return (Math.min(Math.max(time - from, 0), to - from) / (to - from)) * 100
}

/**
 * 누른 위치의 항목 고르기
 * 1. 12px 안에 멈춘 구간이나 목표 달성이 있으면 가장 가까운 것 (짧은 구간도 손가락으로 고를 수 있게 함)
 * 2. 없으면 그 시각의 구간
 */
function pick(event) {
  const { left, width } = bar.value.getBoundingClientRect()
  const x = Math.min(Math.max(event.clientX - left, 0), width)
  const distance = ({ from, to }) =>
    Math.max((offset(from) / 100) * width - x, x - (offset(to) / 100) * width, 0)
  let best = null
  for (const [index, item] of items.value.entries()) {
    const gap = distance(item)
    if (gap > (item.state === 'FOCUS' ? 0 : SNAP_PX)) continue
    const rank = item.state === 'FOCUS' ? SNAP_PX + 1 : gap
    if (best === null || rank < best.rank) best = { index, rank }
  }
  if (best) selected.value = best.index
}

function onPointerDown(event) {
  if (event.button !== 0) return
  bar.value.setPointerCapture(event.pointerId)
  pick(event)
}

function onPointerMove(event) {
  if (bar.value.hasPointerCapture(event.pointerId)) pick(event)
}

function onKeydown(event) {
  const last = items.value.length - 1
  const next = {
    ArrowLeft: Math.max((selected.value ?? 1) - 1, 0),
    ArrowRight: Math.min((selected.value ?? -1) + 1, last),
    Home: 0,
    End: last,
  }[event.key]
  if (next === undefined) return
  event.preventDefault()
  selected.value = next
}
</script>

<template>
  <div v-if="timeline" class="record-timeline">
    <div class="record-readout" :class="{ empty: !current }" aria-hidden="true">
      <template v-if="current">
        <strong :data-state="current.state">{{ current.cause }}</strong>
        <span>{{ detail }}</span>
      </template>
      <span v-else>막대를 누르거나 누른 채 옆으로 밀면 멈춘 이유가 보여요.</span>
    </div>
    <div
      ref="bar"
      class="record-scrubber"
      role="slider"
      tabindex="0"
      aria-label="수련 구간"
      aria-valuemin="1"
      :aria-valuemax="items.length"
      :aria-valuenow="(selected ?? 0) + 1"
      :aria-valuetext="current ? `${current.cause}, ${detail}` : '구간을 고르세요'"
      @pointerdown="onPointerDown"
      @pointermove="onPointerMove"
      @keydown="onKeydown"
    >
      <div class="record-segments">
        <span
          v-for="span in timeline.spans"
          :key="span.from"
          :data-state="span.state"
          :style="{
            left: offset(span.from) + '%',
            width: offset(span.to) - offset(span.from) + '%',
          }"
        ></span>
      </div>
      <i
        v-if="timeline.goalAt !== null"
        class="record-goal"
        :style="{ left: offset(timeline.goalAt) + '%' }"
      ></i>
      <i
        v-if="current"
        class="record-cursor"
        :style="{ left: (offset(current.from) + offset(current.to)) / 2 + '%' }"
      ></i>
    </div>
    <div class="record-ends" aria-hidden="true">
      <span>{{ clock.format(timeline.from) }}</span>
      <span>{{ clock.format(timeline.to) }}</span>
    </div>
    <div class="record-legend">
      <span v-for="state in legend" :key="state" :data-state="state">{{
        STATE_LABELS[state]
      }}</span>
      <span v-if="timeline.goalAt !== null" data-state="GOAL">목표 달성</span>
    </div>
  </div>
</template>

<style scoped>
.record-timeline {
  --focus: #5d745b;
  --stopped: #ba6457;
  --unknown: #88817b;
  --goal: #b8892f;
}
.record-readout {
  display: grid;
  align-content: end;
  min-block-size: 46px;
  font-size: 14px;
  line-height: 1.5;
}
.record-readout.empty {
  color: var(--soft);
}
.record-readout strong {
  font-size: 16px;
}
.record-readout span {
  font-variant-numeric: tabular-nums;
}
/* 세로 스크롤은 그대로 두고 가로로 밀 때만 구간을 고른다. */
.record-scrubber {
  position: relative;
  padding-block: 12px;
  cursor: pointer;
  touch-action: pan-y;
  user-select: none;
  -webkit-user-select: none;
  -webkit-touch-callout: none;
}
.record-segments {
  position: relative;
  height: 18px;
  background: var(--focus);
}
/* 일시정지도 자리 비움처럼 집중률에서 빠지므로 같은 색으로 보여 준다. */
.record-segments span {
  position: absolute;
  inset-block: 0;
  min-inline-size: 3px;
  background: var(--stopped);
}
.record-segments [data-state='FOCUS'] {
  min-inline-size: 0;
  background: var(--focus);
}
.record-segments [data-state='UNKNOWN'] {
  background: var(--unknown);
}
.record-goal,
.record-cursor {
  position: absolute;
  inset-block: 8px;
  inline-size: 3px;
  transform: translateX(-50%);
  background: var(--goal);
  pointer-events: none;
}
.record-cursor {
  inset-block: 5px;
  border-radius: 2px;
  background: var(--ink, #2b2620);
  box-shadow: 0 0 0 1px #fff;
}
.record-ends {
  display: flex;
  justify-content: space-between;
  margin-block-start: -8px;
  color: var(--soft);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}
.record-legend [data-state='PAUSED']::before,
.record-legend [data-state='AWAY']::before {
  background: var(--stopped);
}
.record-legend [data-state='UNKNOWN']::before {
  background: var(--unknown);
}
.record-legend [data-state='GOAL']::before {
  background: var(--goal);
}
</style>
