# RecordSession.vue

[RecordSession.vue](../../../frontend/src/components/panels/RecordSession.vue)

RecordSession에서 수련록 월간 달력을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
<script setup>
// 수련록의 한 회차: 시작 시각, 이름, 분량을 한 줄에 두고, 펼치면 구간 띠와 내공을 보여요.
import { computed } from 'vue'
import { SERVICE_TIME_ZONE, clockFormatter, formatDuration } from '@/lib/dates'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { recordEvents } from '@/lib/records'
import { useJournalStore } from '@/stores/journal'
import { rewardNote } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import RecordTimeline from './RecordTimeline.vue'

const props = defineProps({
  record: { type: Object, required: true },
  index: { type: [String, Number], required: true },
  open: { type: Boolean, default: false },
  restoring: { type: Boolean, default: false },
  origin: { type: String, required: true },
})
```

```vue
      <span class="record-entry-arrow" aria-hidden="true"></span>
    </summary>
    <div v-if="open" class="record-inspect">
      <RecordTimeline :events="events" />
      <p v-if="typeof index === 'string'" class="record-inspect-meta">
        {{ record.subject || `과목 없음 (${FREE_TRAINING})` }}
      </p>
      <div class="record-inspect-stats">
        <div class="record-earned">
          <strong>내공 +{{ record.reward ?? 0 }}</strong>
          <span v-if="note">{{ note }}</span>
```
