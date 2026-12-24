<script setup>
// 수련록(월간 달력 + 날짜별 기록)과 기록 찾기(연도·월·조건으로 걸러 날짜별로 묶기)를 함께 그려요.
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import {
  WEEKDAYS,
  dateRange,
  formatDuration,
  localDate,
  longDayFormatter,
  monthBounds,
  monthFormatter,
  shiftMonth,
} from '@/lib/dates'
import { getRecordCalendar, getRecords, searchRecordDates, searchRecords } from '@/api/records'
import { useApiQuery } from '@/composables/useApiQuery'
import { trainingRecord } from '@/lib/records'
import { listTimelapses } from '@/lib/timelapse'
import { searchTimelapseDays } from '@/lib/timelapseSearch'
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
const videoIds = ref(new Set())

onMounted(async () => {
  try {
    videoIds.value = new Set((await listTimelapses()).map(({ id }) => id))
  } catch {
    // IndexedDB를 사용할 수 없어도 수련록 조회는 계속 제공해요.
  }
})

const view = computed(
  () =>
    yard.recordView ?? {
      date: journal.focusToday(),
      monthAll: false,
      filters: {},
    },
)
const searching = computed(() => view.value.searching)
const today = computed(() => journal.focusToday())
// 다른 화면에서 돌아와 펼쳐 둔 회차를 다시 보여 줄 때만 그 회차로 초점을 옮겨요.
const restoring = ref(view.value.expanded !== undefined)

const monthGrid = ref(null)
const monthAllButton = ref(null)
const resultsDays = ref(null)

/* ---------- 월간 달력 (수련록) ---------- */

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

/**
 * 하루 순공 색상 단계
 * 1. 기록이 없으면 단계 없음
 * 2. 순공 30분 미만 1단계, 1시간 미만 2단계, 2시간 미만 3단계
 * 3. 2시간 이상 4단계
 */
function focusLevel(summary) {
  if (!summary) return null
  const minutes = summary.focusSeconds / 60
  if (minutes < 30) return 1
  if (minutes < 60) return 2
  return minutes < 120 ? 3 : 4
}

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
      level: focusLevel(summary),
      note,
      aria: longDayFormatter.format(localDate(day)) + note,
      pressed: !view.value.monthAll && day === view.value.date,
      current: day === today.value,
    }
  })
  const trailing = (7 - ((padding + days.length) % 7)) % 7
  return { padding, days, trailing }
})

function resetExpansion() {
  view.value.expanded = undefined
  restoring.value = false
}

async function selectDay(day) {
  view.value.date = day
  view.value.monthAll = false
  resetExpansion()
  await nextTick()
  monthGrid.value
    ?.querySelector('[data-record-day][aria-pressed="true"]')
    ?.focus({ preventScroll: true })
}

async function stepMonth(step) {
  view.value.date = shiftMonth(view.value.date, step)
  view.value.monthAll = true
  resetExpansion()
  await nextTick()
  if (step === 1 && nextMonthDisabled.value) monthAllButton.value?.focus()
}

function showMonth() {
  view.value.monthAll = true
  resetExpansion()
}

/* ---------- 기록 찾기 ---------- */

function defaultFilters() {
  const [year, month] = today.value.split('-')
  return {
    year: Number(year),
    month,
    subject: '',
    examId: '',
    kind: '',
    title: '',
    sort: 'NEWEST',
    videoOnly: false,
  }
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
const datesKey = computed(() =>
  searchParams.value
    ? JSON.stringify({ ...searchParams.value, videoOnly: selected.value.videoOnly })
    : null,
)
const matchesKey = computed(() =>
  searchParams.value && view.value.searchDay && !selected.value.videoOnly
    ? JSON.stringify({ ...searchParams.value, date: view.value.searchDay })
    : null,
)
const datesQuery = useApiQuery(
  datesKey,
  async (key, signal) => {
    if (!key) return null
    const { videoOnly, ...params } = JSON.parse(key)
    const result = videoOnly
      ? await searchTimelapseDays(params, signal)
      : await searchRecordDates(params, signal)
    return { key, result }
  },
  '조건에 맞는 날짜를 불러오지 못했어요.',
)
const matchesQuery = useApiQuery(
  matchesKey,
  async (key, signal) => (key ? { key, rows: await searchRecords(JSON.parse(key), signal) } : null),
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
        list: day.date === view.value.searchDay ? listRows(day.rows ?? matches.value) : [],
      })),
    }
  }
  const records = listRows(dayRecords.value)
  const seconds = monthAll
    ? summaries.value.reduce((total, day) => total + day.focusSeconds, 0)
    : records.reduce((total, { record }) => total + record.duration / 1000, 0)
  return {
    heading: monthAll
      ? Number(date.slice(5, 7)) + '월 전체'
      : date === today.value
        ? '오늘'
        : longDayFormatter.format(localDate(date)),
    empty: monthAll ? '날짜를 선택하면 그날 수련이 표시돼요.' : '이날 남긴 수련 기록이 없어요.',
    total: formatDuration(seconds * 1000),
    days: monthAll || !records.length ? [] : [{ day: date, list: records }],
  }
})

async function toggleSearchDay(day) {
  view.value.searchDay = day === view.value.searchDay ? undefined : day
  resetExpansion()
  await nextTick()
  resultsDays.value
    ?.querySelector('[data-record-search-day="' + day + '"]')
    ?.focus({ preventScroll: true })
}

function toggleSession(index) {
  const key = String(index)
  view.value.expanded = view.value.expanded === key ? undefined : key
  restoring.value = false
}
</script>

<template>
  <button
    v-if="!view.searching"
    class="quiet-button"
    type="button"
    @click="yard.openPanel('record-search')"
  >
    기록 찾기
  </button>
  <nav v-if="!searching" class="record-month" aria-label="수련록 월간 달력">
    <div class="record-month-nav">
      <button
        class="record-month-step"
        type="button"
        data-record-month-step="-1"
        aria-label="이전 달"
        @click="stepMonth(-1)"
      >
        ‹
      </button>
      <strong class="record-month-label" aria-live="polite">{{ monthLabel }}</strong>
      <button
        class="record-month-step"
        type="button"
        data-record-month-step="1"
        aria-label="다음 달"
        :disabled="nextMonthDisabled"
        @click="stepMonth(1)"
      >
        ›
      </button>
    </div>
    <div ref="monthGrid" class="record-month-grid">
      <span v-for="weekday in WEEKDAYS" :key="weekday" class="record-month-weekday">{{
        weekday
      }}</span>
      <span v-for="pad in calendar.padding" :key="'pad-' + pad"></span>
      <button
        v-for="cell in calendar.days"
        :key="cell.day"
        class="record-month-day"
        type="button"
        :data-record-day="cell.day"
        :data-focus-level="cell.level"
        :title="cell.note.slice(2) || null"
        :aria-label="cell.aria"
        :aria-pressed="String(cell.pressed)"
        :aria-current="cell.current ? 'date' : null"
        @click="selectDay(cell.day)"
      >
        {{ cell.label }}
      </button>
      <span v-for="pad in calendar.trailing" :key="'trail-' + pad"></span>
    </div>
    <p class="record-month-legend" aria-hidden="true">
      적음<span v-for="level in 4" :key="level" :data-focus-level="level"></span>많음
    </p>
    <button
      ref="monthAllButton"
      class="side-text-button record-month-all"
      type="button"
      data-record-month-all
      :aria-pressed="String(view.monthAll)"
      @click="showMonth"
    >
      이 달 전체
    </button>
  </nav>

  <form
    v-else
    id="record-filters"
    class="record-filters"
    @submit.prevent="search"
    @reset.prevent="resetFilters"
  >
    <label class="schedule-field">
      연도<input
        v-model.number="draft.year"
        name="year"
        type="number"
        min="1000"
        max="9998"
        required
      />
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
        <option v-for="subject in subjects.items" :key="subject.id" :value="subject.id">
          {{ subject.name }}
        </option>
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
    <label class="schedule-field">
      <span>영상 있음</span>
      <input v-model="draft.videoOnly" type="checkbox" />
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
  </form>

  <div class="record-results">
    <div class="record-heading" aria-live="polite" aria-atomic="true">
      <h3 id="record-day-label">{{ results.heading }}</h3>
      <p v-if="!searching">
        <span>순공</span> <strong id="record-total">{{ results.total }}</strong>
      </p>
    </div>
    <div ref="resultsDays" class="record-days">
      <section v-for="group in results.days" :key="group.day" class="record-day">
        <button
          v-if="searching"
          class="record-search-day"
          type="button"
          :data-record-search-day="group.day"
          :aria-expanded="String(group.day === view.searchDay)"
          :aria-controls="group.day === view.searchDay ? 'record-search-day-results' : null"
          @click="toggleSearchDay(group.day)"
        >
          {{ group.label }} · {{ group.sessionCount }}회 ·
          {{ formatDuration(group.focusSeconds * 1000) }}
          <span class="record-entry-arrow" aria-hidden="true"></span>
        </button>
        <ul
          v-if="!searching || group.day === view.searchDay"
          :id="searching ? 'record-search-day-results' : null"
          class="record-lines"
        >
          <li v-for="{ record, index } in group.list" :key="index" class="record-line">
            <RecordSession
              :record="record"
              :index="index"
              :has-device-video="videoIds.has(index) || Boolean(selected.videoOnly && group.rows)"
              :open="String(index) === view.expanded"
              :restoring="restoring"
              :origin="props.name"
              @toggle="toggleSession"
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
    <nav
      v-if="searching && !selected.month && dateResult?.totalDays > dateResult?.size"
      class="side-inline-links"
      aria-label="검색 결과 페이지"
    >
      <button
        class="side-text-button"
        type="button"
        :disabled="dateResult.page === 0"
        @click="changePage(dateResult.page - 1)"
      >
        이전
      </button>
      <span
        >{{ dateResult.page + 1 }} / {{ Math.ceil(dateResult.totalDays / dateResult.size) }}</span
      >
      <button
        class="side-text-button"
        type="button"
        :disabled="(dateResult.page + 1) * dateResult.size >= dateResult.totalDays"
        @click="changePage(dateResult.page + 1)"
      >
        다음
      </button>
    </nav>
  </div>
</template>

<style scoped>
.record-month-day[data-focus-level='1'],
.record-month-legend [data-focus-level='1'] {
  background: #ecc7a8a6;
}
.record-month-day[data-focus-level='2'],
.record-month-legend [data-focus-level='2'] {
  background: #e2a57ec7;
}
.record-month-day[data-focus-level='3'],
.record-month-legend [data-focus-level='3'] {
  background: #d07b57e0;
}
.record-month-day[data-focus-level='4'],
.record-month-legend [data-focus-level='4'] {
  background: #b5503aeb;
}
.record-month-day[data-focus-level='3'],
.record-month-day[data-focus-level='4'] {
  color: #fff5e5;
}
.record-month-day[aria-pressed='true'] {
  box-shadow: inset 0 0 0 2px #873a2e;
}
.record-month-day[aria-pressed='true']:not([data-focus-level]) {
  background: #f1e2c999;
}
.record-month-legend {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 4px;
  margin: 6px 0 0;
  color: var(--soft);
  font-size: 12px;
}
.record-month-legend span {
  width: 12px;
  height: 12px;
  border: 1px solid var(--line);
  border-radius: 2px;
}
.record-month-legend span:first-child {
  margin-inline-start: 2px;
}
.record-month-legend span:last-of-type {
  margin-inline-end: 2px;
}
</style>
