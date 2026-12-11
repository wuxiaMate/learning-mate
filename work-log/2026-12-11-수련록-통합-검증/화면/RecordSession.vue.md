# RecordSession.vue

[RecordSession.vue](../../../frontend/src/components/panels/RecordSession.vue)

RecordSession에서 수련록 통합 검증을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
<script setup>
// 수련록의 한 회차: 시작 시각, 이름, 분량을 한 줄에 두고, 펼치면 구간 띠와 내공을 보여요.
import { computed, onMounted, ref } from 'vue'
import { getRecord } from '@/api/records'
import { useApiQuery } from '@/composables/useApiQuery'
import { SERVICE_TIME_ZONE, clockFormatter, formatDuration } from '@/lib/dates'
import { FREE_TRAINING } from '@/lib/subjectLinks'
```

```vue
const emit = defineEmits(['toggle'])

const journal = useJournalStore()
const yard = useYardStore()
const detailButton = ref(null)

onMounted(() => {
  if (props.restoring && props.open) detailButton.value?.focus({ preventScroll: true })
})

const clock = computed(() => clockFormatter(SERVICE_TIME_ZONE).format(props.record.startedAt))
const detailQuery = useApiQuery(
  () => (props.open && typeof props.index === 'string' ? props.index : null),
```

```vue
    ? trainingRecordDetail(detailQuery.data.value, props.record)
    : props.record,
)
const events = computed(() => recordEvents(detail.value))
const note = computed(() => rewardNote(detail.value).trim())

function onSummaryClick(event) {
  // 한 번에 한 회차만 펼쳐요.
  event.preventDefault()
```

```vue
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
```
