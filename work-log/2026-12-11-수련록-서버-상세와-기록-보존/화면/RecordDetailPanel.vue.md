# RecordDetailPanel.vue

[RecordDetailPanel.vue](../../../frontend/src/components/panels/RecordDetailPanel.vue)

RecordDetailPanel에서 수련록 서버 상세와 기록 보존을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
<script setup>
// 수련 상세: 수련록·기록 찾기에서 연 회차, 또는 방금 마친 수련의 결과를 보여 줘요.
import { computed, ref, watch } from 'vue'
import { getRecord } from '@/api/records'
import { useApiQuery } from '@/composables/useApiQuery'
import { trainingRecordDetail } from '@/lib/records'
import { getNextPlan, getPlan, getSchedule } from '@/api/plans'
import { planFromResponse, scheduleDate } from '@/lib/plans'
import { formatDuration } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
```

```vue

const finished = props.origin === 'session-finish'
const parent = RECORD_PANELS.has(props.origin) ? props.origin : 'records'

const recordId = computed(() => {
  if (finished) return training.result?.entry?.sessionId ?? null
  const key = String(props.record ?? '')
  return key.includes('-') ? key : null
})
const detail = useApiQuery(
  recordId,
  (id, signal) => (id ? getRecord(id, signal) : null),
  '수련 상세를 불러오지 못했어요.',
)
const localEntry = computed(() => {
  if (finished) return training.result?.entry
  return recordId.value
    ? journal.records.find((record) => record.sessionId === recordId.value)
    : journal.records[Number(props.record)]
})
const entry = computed(() => {
  if (detail.data.value?.record.id === recordId.value)
    return trainingRecordDetail(detail.data.value, localEntry.value)
  return finished || !recordId.value ? localEntry.value : null
})
const index = computed(() => journal.records.indexOf(localEntry.value))

const nextServerPlan = ref(undefined)
const planProgress = ref(null)
watch(
```

```vue
    {{ backLabel }}
  </button>
  <p v-if="entry?.status === 'DISCARDED'" class="hint">1초 미만 수련은 수련록에 남기지 않아요.</p>
  <div v-else class="record-detail-body">
    <p v-if="!entry && detail.loading.value" class="hint" role="status">수련 상세를 불러오는 중이에요.</p>
    <div v-else-if="!entry && detail.error.value" class="hint" role="alert">
      {{ detail.error.value }}
      <button class="side-text-button" type="button" @click="detail.refresh">다시 시도</button>
    </div>
    <RoundDetail v-else :record="entry ?? null" :index="index" />
  </div>
  <p v-if="finished && entry?.pushedPlanCount" class="hint" role="status">
    계획 {{ entry.pushedPlanCount }}개가 뒤로 밀렸어요.
  </p>
```
