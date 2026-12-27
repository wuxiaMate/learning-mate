<script setup>
// 수련록의 한 회차: 시작 시각, 이름, 분량을 한 줄에 두고, 펼치면 구간 띠와 내공을 보여요.
import { computed, watch, ref } from 'vue'
import { getRecord } from '@/api/records'
import { useApiQuery } from '@/composables/useApiQuery'
import { SERVICE_TIME_ZONE, clockFormatter, formatDuration } from '@/lib/dates'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { recordEvents, trainingRecordDetail } from '@/lib/records'
import { rewardNote } from '@/lib/reward'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'
import RecordTimeline from './RecordTimeline.vue'

const props = defineProps({
  record: { type: Object, required: true },
  index: { type: [String, Number], required: true },
  open: { type: Boolean, default: false },
  hasDeviceVideo: { type: Boolean, default: false },
  restoring: { type: Boolean, default: false },
  origin: { type: String, required: true },
})
const emit = defineEmits(['toggle'])

const journal = useJournalStore()
const yard = useYardStore()
const detailButton = ref(null)

const clock = computed(() => clockFormatter(SERVICE_TIME_ZONE).format(props.record.startedAt))
const detailQuery = useApiQuery(
  () => (props.open && typeof props.index === 'string' ? props.index : null),
  (id, signal) => (id ? getRecord(id, signal) : null),
  '수련 구간을 불러오지 못했어요.',
)
// 구간 띠가 나타나면 목록 높이가 바뀌므로 첫 조회가 끝난 뒤 위치를 복원한다.
if (props.restoring && props.open) {
  watch(
    detailQuery.loading,
    () => {
      if (!props.open || !detailButton.value) return
      const scroller = detailButton.value.closest('.calendar-sheet-body')
      if (scroller && yard.recordView?.scrollTop != null)
        scroller.scrollTop = yard.recordView.scrollTop
      detailButton.value.scrollIntoView({ block: 'nearest' })
      detailButton.value.focus({ preventScroll: true })
    },
    { flush: 'post', once: true },
  )
}
const detail = computed(() =>
  detailQuery.data.value?.record.id === props.index
    ? trainingRecordDetail(detailQuery.data.value, props.record)
    : props.record,
)
const events = computed(() => recordEvents(detail.value))
const note = computed(() => rewardNote(detail.value).trim())

function openDetail() {
  const scroller = detailButton.value.closest('.calendar-sheet-body')
  if (yard.recordView) yard.recordView.scrollTop = scroller?.scrollTop
  yard.openPanel('record-detail', { record: String(props.index), origin: props.origin })
}

function onSummaryClick(event) {
  // 한 번에 한 회차만 펼쳐요.
  event.preventDefault()
  emit('toggle', props.index)
}
</script>

<template>
  <details class="record-session" name="record-sessions" :data-record="index" :open="open">
    <summary class="record-entry" @click="onSummaryClick">
      <time :datetime="new Date(record.startedAt).toISOString()">{{ clock }}</time>
      <span class="record-marker" aria-hidden="true"></span>
      <span class="record-work"
        ><strong>{{ record.name }}</strong
        >{{ ' ' }}<span class="record-duration">({{ formatDuration(record.duration) }})</span
        ><span
          v-if="hasDeviceVideo || journal.hasTimelapse(record)"
          class="record-video-icon"
          role="img"
          aria-label="타임랩스 있음"
          title="타임랩스 있음"
        ></span
      ></span>
      <span class="record-entry-arrow" aria-hidden="true"></span>
    </summary>
    <div v-if="open" class="record-inspect">
      <RecordTimeline :events="events" :server-segments="detail.segments" />
      <p v-if="detailQuery.error.value" class="hint" role="alert">{{ detailQuery.error.value }}</p>
      <p v-if="typeof index === 'string'" class="record-inspect-meta">
        {{ record.subject || `과목 없음 (${FREE_TRAINING})` }}
      </p>
      <div class="record-inspect-stats">
        <div class="record-earned">
          <strong>내공 +{{ detail.reward ?? 0 }}</strong>
          <span v-if="note">{{ note }}</span>
        </div>
        <button
          ref="detailButton"
          class="side-text-button"
          type="button"
          data-open="record-detail"
          :data-record="index"
          :data-origin="origin"
          @click="openDetail"
        >
          상세히 보기 ›
        </button>
      </div>
    </div>
  </details>
</template>
