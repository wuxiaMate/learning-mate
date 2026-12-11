# RecordsPanel.vue

[RecordsPanel.vue](../../../frontend/src/components/panels/RecordsPanel.vue)

RecordsPanel에서 수련록 월간 달력을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
  monthBounds,
  monthFormatter,
  shiftMonth,
} from '@/lib/dates'
import { getRecordCalendar, getRecords } from '@/api/records'
import { useApiQuery } from '@/composables/useApiQuery'
import { trainingRecord } from '@/lib/records'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'
import RecordSession from './RecordSession.vue'
```

```vue

const month = computed(() => monthBounds(view.value.date))
const monthLabel = computed(() => monthFormatter.format(localDate(month.value.from)))
const nextMonthDisabled = computed(() => month.value.from >= shiftMonth(today.value))
const calendarQuery = useApiQuery(
  () => (searching.value ? null : month.value.from.slice(0, 7)),
  async (key, signal) => ({ key, days: key ? await getRecordCalendar(key, signal) : [] }),
  '수련 달력을 불러오지 못했어요.',
)
const dateQuery = useApiQuery(
  () => (!searching.value && !view.value.monthAll ? view.value.date : null),
  async (key, signal) => ({ key, records: key ? await getRecords(key, signal) : [] }),
  '수련 기록을 불러오지 못했어요.',
)
const summaries = computed(() =>
  calendarQuery.data.value?.key === month.value.from.slice(0, 7)
    ? calendarQuery.data.value.days
    : [],
)
const dayRecords = computed(() =>
  dateQuery.data.value?.key === view.value.date ? dateQuery.data.value.records : [],
)
const listError = computed(() => dateQuery.error.value || calendarQuery.error.value)

const calendar = computed(() => {
  const { from, to } = month.value
  const summaryByDate = new Map(summaries.value.map((day) => [day.date, day]))
  const padding = (localDate(from).getDay() + 6) % 7
  const days = dateRange(from, localDate(to).getDate()).map((day) => {
    const summary = summaryByDate.get(day)
    const note = summary
      ? ', 수련 ' + summary.sessionCount + '회, 순공 ' + formatDuration(summary.focusSeconds * 1000)
      : ''
    return {
      day,
      label: String(Number(day.slice(-2))),
      hasRecord: Boolean(summary),
      note,
      aria: longDayFormatter.format(localDate(day)) + note,
      pressed: !view.value.monthAll && day === view.value.date,
      current: day === today.value,
    }
```

```vue
const results = computed(() => {
  const { date, filters, monthAll } = view.value
  const wholeMonth = !searching.value && monthAll
  const prefix = date.slice(0, 7)
  if (!searching.value) {
    const records = dayRecords.value.map(trainingRecord)
    const summary = summaries.value.find((day) => day.date === date)
    const seconds = wholeMonth
      ? summaries.value.reduce((total, day) => total + day.focusSeconds, 0)
      : summary?.focusSeconds ?? records.reduce((total, record) => total + record.duration / 1000, 0)
    return {
      wholeMonth,
      heading: wholeMonth ? Number(date.slice(5, 7)) + '월 전체' : longDayFormatter.format(localDate(date)),
      empty: wholeMonth ? '날짜를 선택하면 그날 수련이 표시돼요.' : '이날 남긴 수련 기록이 없어요.',
      total: formatDuration(seconds * 1000),
      days: wholeMonth || !records.length ? [] : [{
        day: date,
        list: records.map((record) => ({ record, index: record.sessionId })),
      }],
    }
  }
  const entries = journal.records
    .map((record, index) => ({ record, index, day: journal.recordDate(record) }))
    .filter(({ record, day }) => {
      if (!searching.value) return wholeMonth ? day.startsWith(prefix) : day === date
```

```vue
        class="record-month-day"
        type="button"
        :data-record-day="cell.day"
        :data-has-record="cell.hasRecord ? '' : null"
        :title="cell.note.slice(2) || null"
        :aria-label="cell.aria"
        :aria-pressed="String(cell.pressed)"
        :aria-current="cell.current ? 'date' : null"
        @click="selectDay(cell.day)"
```

```vue
            />
          </li>
        </ul>
      </section>
      <div v-if="!searching && listError" class="journal-empty" role="alert">
        {{ listError }}
        <button class="side-text-button" type="button" @click="calendarQuery.refresh(); dateQuery.refresh()">다시 시도</button>
      </div>
      <p v-else-if="!searching && (dateQuery.loading.value || calendarQuery.loading.value)" class="journal-empty" role="status">불러오는 중이에요.</p>
      <p v-else-if="!results.days.length" class="journal-empty">{{ results.empty }}</p>
    </div>
  </div>
</template>
```
