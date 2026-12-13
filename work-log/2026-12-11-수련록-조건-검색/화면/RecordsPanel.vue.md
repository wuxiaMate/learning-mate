# RecordsPanel.vue

[RecordsPanel.vue](../../../frontend/src/components/panels/RecordsPanel.vue)

RecordsPanel에서 수련록 조건 검색을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
  monthBounds,
  monthFormatter,
  shiftMonth,
} from '@/lib/dates'
import { getRecordCalendar, getRecords, searchRecordDates, searchRecords } from '@/api/records'
import { useApiQuery } from '@/composables/useApiQuery'
import { trainingRecord } from '@/lib/records'
import { PANEL_PROPS } from '@/lib/panel'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { useYardStore } from '@/stores/yard'
import RecordSession from './RecordSession.vue'

const props = defineProps(PANEL_PROPS)
const journal = useJournalStore()
const yard = useYardStore()
const subjects = useSubjectStore()
const exams = useExamStore()

const view = computed(
  () =>
    yard.recordView ?? {
```

```vue
)
const dayRecords = computed(() =>
  dateQuery.data.value?.key === view.value.date ? dateQuery.data.value.records : [],
)

const calendar = computed(() => {
  const { from, to } = month.value
  const summaryByDate = new Map(summaries.value.map((day) => [day.date, day]))
```

```vue
    return {
      day,
      label: String(Number(day.slice(-2))),
      hasRecord: Boolean(summary),
      summary,
      note,
      aria: longDayFormatter.format(localDate(day)) + note,
      pressed: !view.value.monthAll && day === view.value.date,
      current: day === today.value,
```

```vue
  view.value.monthAll = true
  resetExpansion()
}

/* ---------- 기록 찾기 ---------- */

function defaultFilters() {
  const [year, month] = today.value.split('-')
  return { year: Number(year), month, subject: '', examId: '', kind: '', title: '', sort: 'NEWEST' }
}

const draft = reactive({ ...defaultFilters(), ...view.value.filters })
const months = Array.from({ length: 12 }, (_, index) => String(index + 1).padStart(2, '0'))
const selected = computed(() => ({ ...defaultFilters(), ...view.value.filters }))
const searchParams = computed(() => {
  if (!searching.value) return null
  const { year, month, subject, examId, kind, title, sort } = selected.value
  return {
    year,
    month: month || undefined,
    subjectId: subject && subject !== 'none' ? subject : undefined,
    withoutSubject: subject === 'none',
    examId: examId || undefined,
    kind: kind || undefined,
    title: title.trim() || undefined,
    sort: month ? undefined : sort,
    page: view.value.searchPage ?? 0,
  }
})
const datesKey = computed(() => searchParams.value ? JSON.stringify(searchParams.value) : null)
const matchesKey = computed(() =>
  searchParams.value && view.value.searchDay
    ? JSON.stringify({ ...searchParams.value, date: view.value.searchDay })
    : null,
)
const datesQuery = useApiQuery(
  datesKey,
  async (key, signal) => key ? { key, result: await searchRecordDates(JSON.parse(key), signal) } : null,
  '조건에 맞는 날짜를 불러오지 못했어요.',
)
const matchesQuery = useApiQuery(
  matchesKey,
  async (key, signal) => key ? { key, rows: await searchRecords(JSON.parse(key), signal) } : null,
  '선택한 날짜의 기록을 불러오지 못했어요.',
)
const dateResult = computed(() =>
  datesQuery.data.value?.key === datesKey.value ? datesQuery.data.value.result : null,
)
const matches = computed(() =>
  matchesQuery.data.value?.key === matchesKey.value ? matchesQuery.data.value.rows : [],
)
const listError = computed(() =>
  searching.value
    ? datesQuery.error.value || matchesQuery.error.value
    : calendarQuery.error.value || dateQuery.error.value,
)
const loading = computed(() =>
  searching.value
    ? datesQuery.loading.value || Boolean(matchesKey.value && matchesQuery.loading.value)
    : calendarQuery.loading.value || Boolean(!view.value.monthAll && dateQuery.loading.value),
)

function retry() {
  if (searching.value) {
    if (datesQuery.error.value) datesQuery.refresh()
    if (matchesQuery.error.value) matchesQuery.refresh()
  } else {
    if (calendarQuery.error.value) calendarQuery.refresh()
    if (dateQuery.error.value) dateQuery.refresh()
  }
}

function search() {
  view.value.filters = { ...draft }
  changePage(0)
}

function changePage(page) {
  view.value.searchPage = page
  view.value.searchDay = undefined
  resetExpansion()
}

function resetFilters() {
  Object.assign(draft, defaultFilters())
  search()
}

function listRows(rows) {
  return rows.map(trainingRecord).map((record) => ({ record, index: record.sessionId }))
}

const results = computed(() => {
  const { date, monthAll } = view.value
  if (searching.value) {
    const days = dateResult.value?.days ?? []
    return {
      heading: '찾은 기록 (' + (dateResult.value?.totalDays ?? 0) + '일)',
      empty: '조건에 맞는 수련 기록이 없어요.',
      days: days.map((day) => ({
        ...day,
        day: day.date,
        label: longDayFormatter.format(localDate(day.date)),
        list: day.date === view.value.searchDay ? listRows(matches.value) : [],
      })),
    }
  }
  const records = listRows(dayRecords.value)
  const seconds = monthAll
    ? summaries.value.reduce((total, day) => total + day.focusSeconds, 0)
    : records.reduce((total, { record }) => total + record.duration / 1000, 0)
  return {
    heading: monthAll ? Number(date.slice(5, 7)) + '월 전체' : longDayFormatter.format(localDate(date)),
    empty: monthAll ? '날짜를 선택하면 그날 수련이 표시돼요.' : '이날 남긴 수련 기록이 없어요.',
    total: formatDuration(seconds * 1000),
    days: monthAll || !records.length ? [] : [{ day: date, list: records }],
  }
})

async function toggleSearchDay(day) {
```

```vue
        :aria-pressed="String(cell.pressed)"
        :aria-current="cell.current ? 'date' : null"
        @click="selectDay(cell.day)"
      >
        <span>{{ cell.label }}</span>
        <small v-if="cell.summary" class="record-calendar-total">
          {{ cell.summary.sessionCount }}회<br />{{ formatDuration(cell.summary.focusSeconds * 1000) }}
        </small>
      </button>
    </div>
    <button
      ref="monthAllButton"
```

```vue
      이 달 전체
    </button>
  </nav>

  <form v-else id="record-filters" class="record-filters" @submit.prevent="search" @reset.prevent="resetFilters">
    <label class="schedule-field">
      연도<input v-model.number="draft.year" name="year" type="number" min="1000" max="9998" required />
    </label>
    <label class="schedule-field">
      월<select v-model="draft.month" name="month">
        <option value="">전체</option>
        <option v-for="value in months" :key="value" :value="value">{{ Number(value) }}월</option>
      </select>
    </label>
    <label class="schedule-field">
      과목<select v-model="draft.subject" name="subject">
        <option value="">전체</option>
        <option value="none">과목 없음</option>
        <option v-for="subject in subjects.items" :key="subject.id" :value="subject.id">{{ subject.name }}</option>
      </select>
    </label>
    <label class="schedule-field">
      시험<select v-model="draft.examId" name="exam">
        <option value="">전체</option>
        <option v-for="exam in exams.items" :key="exam.id" :value="exam.id">{{ exam.name }}</option>
      </select>
    </label>
    <label class="schedule-field">
      수련 방식<select v-model="draft.kind" name="kind">
        <option value="">전체</option>
        <option value="SECLUSION">폐관 수련</option>
        <option value="BREATHING">운기 조식</option>
      </select>
    </label>
    <label class="schedule-field">
      수련 이름<input v-model="draft.title" name="title" maxlength="100" />
    </label>
    <label v-if="!draft.month" class="schedule-field">
      날짜 정렬<select v-model="draft.sort" name="sort">
        <option value="NEWEST">최신순</option>
        <option value="OLDEST">오래된 순</option>
      </select>
    </label>
    <div class="side-inline-links">
      <button class="side-text-button" type="reset">필터 초기화</button>
      <button class="side-text-button" type="submit">조회</button>
    </div>
```

```vue

  <div class="record-results">
    <div class="record-heading" aria-live="polite" aria-atomic="true">
      <h3 id="record-day-label">{{ results.heading }}</h3>
      <p v-if="!searching">
        <span>순공</span> <strong id="record-total">{{ results.total }}</strong>
      </p>
    </div>
    <div ref="resultsDays" class="record-days">
```

```vue
          :aria-expanded="String(group.day === view.searchDay)"
          :aria-controls="group.day === view.searchDay ? 'record-search-day-results' : null"
          @click="toggleSearchDay(group.day)"
        >
          {{ group.label }} · {{ group.sessionCount }}회 · {{ formatDuration(group.focusSeconds * 1000) }}
          <span class="record-entry-arrow" aria-hidden="true"></span>
        </button>
        <ul
          v-if="!searching || group.day === view.searchDay"
          :id="searching ? 'record-search-day-results' : null"
          class="record-lines"
```

```vue
            />
          </li>
        </ul>
      </section>
      <div v-if="listError" class="journal-empty" role="alert">
        {{ listError }}
        <button class="side-text-button" type="button" @click="retry">다시 시도</button>
      </div>
      <p v-else-if="loading" class="journal-empty" role="status">불러오는 중이에요.</p>
      <p v-else-if="!results.days.length" class="journal-empty">{{ results.empty }}</p>
    </div>
    <nav v-if="searching && !selected.month && dateResult?.totalDays > dateResult?.size"
      class="side-inline-links" aria-label="검색 결과 페이지">
      <button class="side-text-button" type="button" :disabled="dateResult.page === 0"
        @click="changePage(dateResult.page - 1)">이전</button>
      <span>{{ dateResult.page + 1 }} / {{ Math.ceil(dateResult.totalDays / dateResult.size) }}</span>
      <button class="side-text-button" type="button" :disabled="(dateResult.page + 1) * dateResult.size >= dateResult.totalDays"
        @click="changePage(dateResult.page + 1)">다음</button>
    </nav>
  </div>
</template>

<style scoped>
.record-calendar-total { display: block; font-size: 0.65rem; line-height: 1.2; }
.record-month-day[data-has-record]::after { display: none; }
</style>
```
