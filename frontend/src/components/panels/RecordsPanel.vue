<script setup>
// 수련록(월간 달력 + 날짜별 기록)과 기록 찾기(연도·월·조건으로 걸러 날짜별로 묶기)를 함께 그려요.
import { computed, nextTick, reactive, ref } from 'vue'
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
import { getRecordCalendar, getRecords } from '@/api/records'
import { useApiQuery } from '@/composables/useApiQuery'
import { trainingRecord } from '@/lib/records'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'
import RecordSession from './RecordSession.vue'

const props = defineProps(PANEL_PROPS)
const journal = useJournalStore()
const yard = useYardStore()

const view = computed(
  () =>
    yard.recordView ?? {
      date: journal.focusToday(),
      monthAll: true,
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
  })
  return { padding, days }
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

/* ---------- 기록 찾기 조건 ---------- */

function defaultFilters() {
  const [year, month] = today.value.split('-')
  return { year, month, subject: '', tag: '', mode: '', exam: '', hasVideo: false }
}

const draft = reactive({
  ...defaultFilters(),
  year: view.value.date.slice(0, 4),
  month: view.value.date.slice(5, 7),
  ...view.value.filters,
  hasVideo: Boolean(view.value.filters.hasVideo),
})

const years = computed(() => {
  const current = today.value.slice(0, 4)
  const values = new Set([
    current,
    ...journal.records.map((record) => journal.recordDate(record).slice(0, 4)),
  ])
  return [...values].sort().reverse()
})
const months = Array.from({ length: 12 }, (_, index) => String(index + 1).padStart(2, '0'))

function filterNames(key) {
  const names = new Set(journal.groups[key].map((item) => item.name))
  for (const record of journal.records) if (record[key]) names.add(record[key])
  return [...names]
}

const subjectOptions = computed(() => filterNames('subject'))
const tagOptions = computed(() => filterNames('tag'))

function search() {
  const { year, month, hasVideo, ...filters } = draft
  view.value.date = year + '-' + month + '-01'
  view.value.filters = { ...filters, hasVideo }
  view.value.expanded = undefined
  view.value.searchDay = undefined
  restoring.value = false
}

function onSubmit(event) {
  if (!event.target.reportValidity()) return
  search()
}

function resetFilters() {
  Object.assign(draft, defaultFilters())
  search()
}

/* ---------- 결과 ---------- */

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
      return (
        day.startsWith(prefix) &&
        (!filters.hasVideo || journal.hasTimelapse(record)) &&
        ['subject', 'tag', 'mode', 'exam'].every(
          (key) => !filters[key] || record[key] === filters[key],
        )
      )
    })
    .sort((a, b) => b.day.localeCompare(a.day) || a.record.startedAt - b.record.startedAt)
  const byDay = new Map()
  for (const entry of entries) {
    if (!byDay.has(entry.day)) byDay.set(entry.day, [])
    byDay.get(entry.day).push(entry)
  }
  const heading = searching.value
    ? '찾은 기록 (' + byDay.size + '일)'
    : wholeMonth
      ? Number(date.slice(5, 7)) + '월 전체'
      : date === today.value
        ? '오늘'
        : longDayFormatter.format(localDate(date))
  const empty = searching.value
    ? '조건에 맞는 수련 기록이 없어요.'
    : wholeMonth
      ? '이 달에 남긴 수련 기록이 없어요.'
      : '이날 남긴 수련 기록이 없어요.'
  return {
    wholeMonth,
    heading,
    empty,
    total: formatDuration(journal.totalDuration(entries.map((entry) => entry.record))),
    days: [...byDay].map(([day, list]) => ({
      day,
      label: longDayFormatter.format(localDate(day)),
      list,
    })),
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
        :data-has-record="cell.hasRecord ? '' : null"
        :title="cell.note.slice(2) || null"
        :aria-label="cell.aria"
        :aria-pressed="String(cell.pressed)"
        :aria-current="cell.current ? 'date' : null"
        @click="selectDay(cell.day)"
      >
        {{ cell.label }}
      </button>
    </div>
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
    novalidate
    @submit.prevent="onSubmit"
    @reset.prevent="resetFilters"
  >
    <label class="schedule-field"
      >연도<select v-model="draft.year" name="year" required @change="search">
        <option v-for="year in years" :key="year" :value="year">{{ year }}년</option>
      </select></label
    >
    <label class="schedule-field"
      >월<select v-model="draft.month" name="month" required @change="search">
        <option v-for="value in months" :key="value" :value="value">{{ Number(value) }}월</option>
      </select></label
    >
    <label class="schedule-field"
      >과목<select v-model="draft.subject" name="subject">
        <option value="">전체</option>
        <option v-for="subject in subjectOptions" :key="subject" :value="subject">
          {{ subject }}
        </option>
      </select></label
    >
    <label class="schedule-field"
      >태그<select v-model="draft.tag" name="tag">
        <option value="">전체</option>
        <option v-for="tag in tagOptions" :key="tag" :value="tag">{{ tag }}</option>
      </select></label
    >
    <label class="schedule-field"
      >측정 방식<select v-model="draft.mode" name="mode">
        <option value="">전체</option>
        <option value="manual">수동</option>
        <option value="camera">AI 카메라</option>
      </select></label
    >
    <label class="schedule-field"
      >시험<select v-model="draft.exam" name="exam">
        <option value="">전체</option>
        <option v-for="exam in journal.examOptions" :key="exam.id" :value="exam.id">
          {{ exam.name }}
        </option>
      </select></label
    >
    <label class="record-video-filter"
      ><input v-model="draft.hasVideo" type="checkbox" name="hasVideo" /> 영상이 있는 기록만</label
    >
    <div class="side-inline-links">
      <button class="side-text-button" type="reset">필터 초기화</button>
      <button class="side-text-button" type="submit">조회</button>
    </div>
  </form>

  <div class="record-results">
    <div class="record-heading" aria-live="polite" aria-atomic="true">
      <h3 id="record-day-label">{{ results.heading }}</h3>
      <p>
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
          {{ group.label }}<span class="record-entry-arrow" aria-hidden="true"></span>
        </button>
        <h4 v-else-if="results.wholeMonth">{{ group.label }}</h4>
        <ul
          v-if="!searching || group.day === view.searchDay"
          :id="searching ? 'record-search-day-results' : null"
          class="record-lines"
        >
          <li v-for="{ record, index } in group.list" :key="index" class="record-line">
            <RecordSession
              :record="record"
              :index="index"
              :open="String(index) === view.expanded"
              :restoring="restoring"
              :origin="props.name"
              @toggle="toggleSession"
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
