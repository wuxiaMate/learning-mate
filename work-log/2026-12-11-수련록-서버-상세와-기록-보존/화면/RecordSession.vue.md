# RecordSession.vue

[RecordSession.vue](../../../frontend/src/components/panels/RecordSession.vue)

RecordSession에서 수련록 서버 상세와 기록 보존을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
<script setup>
// 수련록의 한 회차: 시작 시각, 이름, 분량을 한 줄에 두고, 펼치면 구간 띠와 내공을 보여요.
import { computed } from 'vue'
import { getRecord } from '@/api/records'
import { useApiQuery } from '@/composables/useApiQuery'
import { SERVICE_TIME_ZONE, clockFormatter, formatDuration } from '@/lib/dates'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { recordEvents, trainingRecordDetail } from '@/lib/records'
import { useJournalStore } from '@/stores/journal'
import { rewardNote } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import RecordTimeline from './RecordTimeline.vue'
```

```vue
const journal = useJournalStore()
const yard = useYardStore()

const clock = computed(() => clockFormatter(SERVICE_TIME_ZONE).format(props.record.startedAt))
const detailQuery = useApiQuery(
  () => (props.open && typeof props.index === 'string' ? props.index : null),
  (id, signal) => (id ? getRecord(id, signal) : null),
  '수련 구간을 불러오지 못했어요.',
)
const detail = computed(() =>
  detailQuery.data.value?.record.id === props.index
    ? trainingRecordDetail(detailQuery.data.value, props.record)
    : props.record,
)
const events = computed(() => recordEvents(detail.value))
const note = computed(() => rewardNote(props.record).trim())

function onSummaryClick(event) {
  // 한 번에 한 회차만 펼쳐요.
```

```vue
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
```
