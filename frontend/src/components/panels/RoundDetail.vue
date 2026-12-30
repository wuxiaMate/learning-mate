<script setup>
// 한 회차의 상세: 기록 수정, 목표·실제 순공과 내공, 수련 구간, 이벤트 기록, 타임랩스
import { computed, nextTick, ref } from 'vue'
import { SERVICE_TIME_ZONE, clockFormatter, formatDuration } from '@/lib/dates'
import { recordEvents, recordTimeline } from '@/lib/records'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { rewardReasons } from '@/lib/reward'
import { useJournalStore } from '@/stores/journal'
import DeviceTimelapse from './DeviceTimelapse.vue'
import RecordEditForm from './RecordEditForm.vue'
import RecordTimelapse from './RecordTimelapse.vue'
import RecordTimeline from './RecordTimeline.vue'

const props = defineProps({
  record: { type: Object, default: null },
  index: { type: Number, required: true },
})
const emit = defineEmits(['saved'])
const journal = useJournalStore()

const editing = ref(false)
const message = ref('')
const editButton = ref(null)
const statusLine = ref(null)
const formKey = ref(0)

const started = computed(() => {
  const date = new Intl.DateTimeFormat('ko-KR', {
    month: 'long',
    day: 'numeric',
    weekday: 'short',
    timeZone: SERVICE_TIME_ZONE,
  })
  return (
    date.format(props.record.startedAt) +
    ' ' +
    clockFormatter(SERVICE_TIME_ZONE).format(props.record.startedAt)
  )
})

const labels = computed(() => {
  const record = props.record
  return [
    record.subject || `과목 없음 (${FREE_TRAINING})`,
    record.tag,
    journal.examName(record.exam, record.examName) || (record.exam && '이전에 연결한 시험'),
    record.mode === 'camera'
      ? 'AI 카메라'
      : record.mode === 'camera-connected'
        ? '카메라 연결'
        : record.mode === 'manual'
          ? '직접 재기'
          : '',
  ].filter(Boolean)
})

const metrics = computed(() => {
  const record = props.record
  const goals = Number.isFinite(record.target) && record.target > 0
  return [
    ...(goals ? [['목표 순공', formatDuration(record.target)]] : []),
    ['실제 순공', formatDuration(record.duration)],
    ...(goals ? [['달성률', Math.floor((record.duration * 100) / record.target) + '%']] : []),
    ...(Number.isFinite(record.focusRate) ? [['집중률', record.focusRate + '%']] : []),
    ...(goals && record.duration > record.target
      ? [['넘친 시간', formatDuration(record.duration - record.target)]]
      : []),
    ['수련 내공', '+' + (record.reward ?? 0), rewardReasons(record).join(' · ')],
  ]
})

const events = computed(() => recordEvents(props.record))
const hasTimeline = computed(() => recordTimeline(events.value, props.record?.segments) !== null)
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
  ['판정 불가', props.record.unknownSeconds * 1000],
  ['일시정지', props.record.pausedSeconds * 1000],
])
function startEdit() {
  formKey.value += 1
  editing.value = true
  message.value = ''
}

async function stopEdit() {
  editing.value = false
  await nextTick()
  editButton.value?.focus()
}

async function onSaved() {
  editing.value = false
  message.value = '기록을 저장했어요.'
  emit('saved')
  await nextTick()
  editButton.value?.focus()
}

async function onVideoDeleted() {
  message.value = '영상을 삭제했어요.'
  await nextTick()
  statusLine.value?.focus()
}
</script>

<template>
  <p v-if="!record" class="journal-empty">수련 기록을 찾을 수 없어요.</p>
  <template v-else>
    <div class="record-detail-heading">
      <div>
        <h3>{{ record.roundNo ? '제 ' + record.roundNo + '회 수련 · ' : '' }}{{ record.name }}</h3>
        <p class="record-inspect-meta">
          <time :datetime="new Date(record.startedAt).toISOString()">{{ started }}</time>
          <span v-for="label in labels" :key="label">{{ label }}</span>
        </p>
      </div>
      <button
        ref="editButton"
        class="side-text-button record-detail-edit"
        type="button"
        :hidden="(!record.sessionId && index < 0) || editing"
        @click="startEdit"
      >
        기록 수정
      </button>
    </div>
    <div class="record-detail-editor" :hidden="!editing">
      <RecordEditForm
        v-if="editing"
        :key="formKey"
        :index="index"
        :record="record"
        @cancel="stopEdit"
        @saved="onSaved"
      />
    </div>
    <p
      ref="statusLine"
      class="hint record-detail-status"
      role="status"
      tabindex="-1"
      :hidden="!message || editing"
    >
      {{ message }}
    </p>
    <section v-if="record.note && !editing" class="record-detail-section">
      <h4>수련 메모</h4>
      <p class="record-note">{{ record.note }}</p>
    </section>
    <dl class="overview-totals record-detail-metrics">
      <div v-for="[label, value, note] in metrics" :key="label">
        <dt>{{ label }}</dt>
        <dd>
          {{ value }} <small v-if="note" class="record-metric-note">{{ note }}</small>
        </dd>
      </div>
    </dl>
    <p v-if="endReason" class="hint" role="status">자동 종료 · {{ endReason }}</p>
    <section v-if="isServerRecord || hasTimeline" class="record-detail-section">
      <h4>수련 구간</h4>
      <RecordTimeline :events="events" :server-segments="record.segments" />
      <dl v-if="isServerRecord" class="overview-totals record-state-totals">
        <div v-for="[label, value] in stateTotals" :key="label">
          <dt>{{ label }}</dt>
          <dd>{{ formatDuration(value) }}</dd>
        </div>
      </dl>
    </section>
    <DeviceTimelapse v-if="record.sessionId && record.status !== 'DISCARDED'" :record="record" />
    <section v-else-if="journal.hasTimelapse(record)" class="record-detail-section">
      <h4>타임랩스 (예시)</h4>
      <RecordTimelapse :name="record.name" :index="index" @deleted="onVideoDeleted" />
    </section>
  </template>
</template>

<style scoped>
.record-note {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
</style>
