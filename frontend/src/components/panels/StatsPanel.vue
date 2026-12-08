<script setup>
// 순공 통계: 선택 기간과 합계를 먼저 보여 주고, 주간·짧은 기간은 막대, 월간·긴 기간은 잔디 달력을 그려요.
// 막대나 날짜를 누르면 과목별·시간대별 순공을 그날로 좁혀요.
import { computed, nextTick, ref, watch } from 'vue'
import {
  MINUTE,
  SERVICE_TIME_ZONE,
  WEEKDAYS,
  dateRange,
  daysBetween,
  formatDuration,
  intervalLabel,
  localDate,
  longDayFormatter,
  monthBounds,
  monthFormatter,
  shiftDate,
  shiftMonth,
  weekBounds,
} from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const journal = useJournalStore()
const yard = useYardStore()
const state = yard.stats

const root = ref(null)
const rangeForm = ref(null)
const toInput = ref(null)
const draftFrom = ref('')
const draftTo = ref('')

function bounds(day, period) {
  return period === 'week' ? weekBounds(day) : monthBounds(day)
}

const today = computed(() => journal.focusToday())
const searching = computed(() => state.period === 'range')
const range = computed(() =>
  searching.value ? state.range : bounds(state.date || today.value, state.period),
)
const collected = computed(() => {
  const { from, to } = range.value
  const entries = []
  const selectedEntries = []
  const daily = new Map()
  for (const record of journal.records) {
    const day = journal.recordDate(record)
    if (day < from || day > to) continue
    entries.push(record)
    if (day === state.selectedDay) selectedEntries.push(record)
    daily.set(day, (daily.get(day) ?? 0) + record.duration)
  }
  return { entries, selectedEntries, daily }
})

const goalNote = computed(() => {
  const { from, to } = range.value
  const reference = today.value < from ? from : today.value > to ? to : today.value
  const day = state.selectedDay || reference
  const mark = dayMark(day, collected.value.daily.get(day) ?? 0)
  if (mark.goal === null) return ''
  const achievement = state.selectedDay
    ? mark.duration >= mark.goal
      ? ' · 달성'
      : ' · 미달성'
    : ''
  return '하루 목표 ' + formatDuration(mark.goal) + achievement
})

const spanLabel = computed(() => intervalLabel(range.value, today.value, state.period))
const total = computed(() => formatDuration(journal.totalDuration(collected.value.entries)))
const nextDisabled = computed(
  () => !searching.value && range.value.from >= bounds(today.value, state.period).from,
)

const days = computed(() => 1 + daysBetween(range.value.from, range.value.to))
const showCalendar = computed(() => state.period === 'month' || days.value > 7)
const chartMonth = computed(() =>
  searching.value ? state.rangeMonth || shiftMonth(range.value.from) : range.value.from,
)
const chartTitle = computed(() =>
  showCalendar.value ? '월간 잔디' : state.period === 'week' ? '요일별 순공' : '날짜별 순공',
)
const monthNav = computed(() => ({
  hidden: !searching.value || !showCalendar.value,
  label: monthFormatter.format(localDate(chartMonth.value)),
  previousDisabled: chartMonth.value <= shiftMonth(range.value.from),
  nextDisabled: chartMonth.value >= shiftMonth(range.value.to),
}))

/**
 * 통계 날짜별 목표와 달성률 표시
 * 1. 오늘까지 각 날짜에 적용된 목표를 조회
 * 2. 목표가 있는 날의 순공을 해당 목표와 비교해 달성률 추가
 */
function dayMark(day, duration) {
  let label = longDayFormatter.format(localDate(day)) + ', 순공 ' + formatDuration(duration)
  const current = day === today.value
  const minutes = day <= today.value ? journal.goalForDate(day) : null
  const goal = minutes === null ? null : minutes * MINUTE
  if (goal !== null) {
    label += ', 하루 목표의 ' + Math.min(100, Math.round((duration / goal) * 100)) + '%'
  }
  return { day, duration, goal, label, current, pressed: day === state.selectedDay }
}

const dailyChart = computed(() => {
  const { daily } = collected.value
  const marks = dateRange(range.value.from, days.value).map((day) =>
    dayMark(day, daily.get(day) ?? 0),
  )
  const peak = Math.max(1, ...marks.map(({ goal, duration }) => Math.max(goal ?? 0, duration)))
  return {
    style: { '--day-columns': marks.length },
    columns: marks.map((mark, index) => ({
      ...mark,
      value: mark.duration ? formatDuration(mark.duration) : '–',
      height: (100 * mark.duration) / peak + '%',
      goalHeight: mark.goal === null ? null : (100 * mark.goal) / peak + '%',
      name:
        state.period === 'week'
          ? WEEKDAYS[index]
          : Number(mark.day.slice(5, 7)) + '/' + Number(mark.day.slice(8)),
    })),
  }
})

const heatmap = computed(() => {
  const { daily } = collected.value
  const month = chartMonth.value
  const padding = (localDate(month).getDay() + 6) % 7
  const length = localDate(shiftDate(shiftMonth(month, 1), -1)).getDate()
  const cells = dateRange(month, length).map((day) => {
    if (day < range.value.from || day > range.value.to) return { day, blank: true }
    const duration = daily.get(day) ?? 0
    return {
      ...dayMark(day, duration),
      text: String(Number(day.slice(-2))),
      level: Math.min(4, Math.ceil(duration / (30 * MINUTE))),
    }
  })
  return { padding, cells }
})

const breakdown = computed(() => {
  const entries = state.selectedDay ? collected.value.selectedEntries : collected.value.entries
  const subjects = new Map()
  for (const record of entries) {
    const subject = record.subject || FREE_TRAINING
    subjects.set(subject, (subjects.get(subject) ?? 0) + record.duration)
  }
  const sum = journal.totalDuration(entries)
  const rows = (list) =>
    list.map(([label, duration]) => ({
      label,
      duration: formatDuration(duration),
      share: (sum ? (100 * duration) / sum : 0) + '%',
    }))
  const clock = journal.timeBuckets(entries)
  return {
    title: state.selectedDay ? longDayFormatter.format(localDate(state.selectedDay)) : '기간 전체',
    empty: state.selectedDay ? '이날 수련 기록이 없어요.' : '이 기간에 수련 기록이 없어요.',
    subjects: rows([...subjects].sort((a, b) => b[1] - a[1])),
    times: rows([clock.at(-1), ...clock.slice(0, -1)]),
  }
})

// 직접 선택 기간을 다시 그릴 때마다 입력 칸을 현재 기간으로 맞춰요.
watch(
  () => [searching.value, range.value?.from, range.value?.to, state.selectedDay],
  () => {
    if (!searching.value) return
    draftFrom.value = range.value.from
    draftTo.value = range.value.to
  },
  { immediate: true },
)

async function focusDay(day) {
  await nextTick()
  root.value?.querySelector('[data-stats-day="' + day + '"]')?.focus({ preventScroll: true })
}

function selectDay(day) {
  state.selectedDay = day === state.selectedDay ? undefined : day
  focusDay(day)
}

function showAll() {
  const day = state.selectedDay
  state.selectedDay = undefined
  focusDay(day)
}

async function keepFocus(event) {
  const button = event.currentTarget
  await nextTick()
  if (button.disabled) button.parentElement.querySelector('button:enabled')?.focus()
}

function setPeriod(next, event) {
  state.selectedDay = undefined
  if (next === 'range') state.range ??= bounds(state.date || today.value, state.period)
  state.period = next
  toInput.value?.setCustomValidity('')
  keepFocus(event)
}

function stepPeriod(step, event) {
  state.selectedDay = undefined
  const current = state.date || today.value
  state.date = !step
    ? undefined
    : state.period === 'week'
      ? shiftDate(current, step * 7)
      : shiftMonth(current, step)
  keepFocus(event)
}

function stepMonth(step, event) {
  state.selectedDay = undefined
  state.rangeMonth = shiftMonth(state.rangeMonth || state.range.from, step)
  keepFocus(event)
}

function submitRange() {
  const from = draftFrom.value
  const to = draftTo.value
  toInput.value.setCustomValidity(to < from ? '종료일을 시작일 이후로 정해 주세요.' : '')
  if (!rangeForm.value.reportValidity()) return
  state.range = { from, to }
  state.rangeMonth = shiftMonth(from)
  state.selectedDay = undefined
}
</script>

<template>
  <section id="journal-stats" ref="root" class="side-data">
    <div class="stats-overview">
      <div class="stats-summary" aria-live="polite" aria-atomic="true">
        <p class="stats-span">{{ spanLabel }}</p>
        <p class="stats-total">
          <strong>{{ total }}</strong> <span>순공</span>
        </p>
      </div>
      <div class="stats-tools">
        <div class="journal-period" role="group" aria-label="통계 기간">
          <button
            v-for="[period, label] in [
              ['week', '주간'],
              ['month', '월간'],
              ['range', '기간 선택'],
            ]"
            :key="period"
            type="button"
            :data-stats-period="period"
            :aria-pressed="String(state.period === period)"
            @click="setPeriod(period, $event)"
          >
            {{ label }}
          </button>
        </div>
        <div class="stats-date-nav" role="group" aria-label="통계 기간 이동" :hidden="searching">
          <button
            type="button"
            data-stats-step="-1"
            aria-label="이전 기간"
            @click="stepPeriod(-1, $event)"
          >
            ‹
          </button>
          <button
            type="button"
            data-stats-step="0"
            aria-live="polite"
            @click="stepPeriod(0, $event)"
          >
            {{ state.period === 'week' ? '이번 주' : '이번 달' }}
          </button>
          <button
            type="button"
            data-stats-step="1"
            aria-label="다음 기간"
            :disabled="nextDisabled"
            @click="stepPeriod(1, $event)"
          >
            ›
          </button>
        </div>
      </div>
    </div>

    <form
      ref="rangeForm"
      class="stats-range"
      :hidden="!searching"
      @submit.prevent.stop="submitRange"
      @input="toInput?.setCustomValidity('')"
    >
      <label class="schedule-field"
        >시작일<input v-model="draftFrom" type="date" name="from" required
      /></label>
      <label class="schedule-field"
        >종료일<input ref="toInput" v-model="draftTo" type="date" name="to" required
      /></label>
      <button class="side-text-button" type="submit">조회</button>
    </form>

    <section class="stats-trend" aria-labelledby="stats-chart-title">
      <header class="stats-chart-heading">
        <h3 id="stats-chart-title">{{ chartTitle }}</h3>
        <div
          class="stats-date-nav stats-month-nav"
          role="group"
          aria-label="잔디 달력 월 이동"
          :hidden="monthNav.hidden"
        >
          <button
            type="button"
            data-stats-month-step="-1"
            aria-label="이전 달"
            :disabled="monthNav.previousDisabled"
            @click="stepMonth(-1, $event)"
          >
            ‹
          </button>
          <span class="stats-calendar-month" aria-live="polite">{{ monthNav.label }}</span>
          <button
            type="button"
            data-stats-month-step="1"
            aria-label="다음 달"
            :disabled="monthNav.nextDisabled"
            @click="stepMonth(1, $event)"
          >
            ›
          </button>
        </div>
        <span v-if="goalNote" class="stats-goal-note" aria-live="polite">{{ goalNote }}</span>
      </header>
      <div class="stats-chart">
        <div v-if="showCalendar" class="stats-calendar">
          <div class="stats-heatmap">
            <span v-for="weekday in WEEKDAYS" :key="weekday">{{ weekday }}</span>
            <span v-for="pad in heatmap.padding" :key="'pad-' + pad"></span>
            <template v-for="cell in heatmap.cells" :key="cell.day">
              <span v-if="cell.blank"></span>
              <button
                v-else
                class="stats-cell"
                type="button"
                :data-stats-day="cell.day"
                :data-level="cell.level"
                aria-controls="stats-detail"
                :aria-pressed="String(cell.pressed)"
                :aria-current="cell.current ? 'date' : null"
                :title="cell.label"
                :aria-label="cell.label"
                @click="selectDay(cell.day)"
              >
                {{ cell.text }}
              </button>
            </template>
          </div>
          <div class="stats-legend">
            <span>0분</span>
            <span class="stats-legend-swatches" aria-hidden="true">
              <span v-for="level in 5" :key="level" :data-level="level - 1"></span>
            </span>
            <span>90분 초과</span>
          </div>
        </div>
        <div v-else class="stats-daily-chart" :style="dailyChart.style">
          <div class="stats-guide" aria-hidden="true"></div>
          <button
            v-for="column in dailyChart.columns"
            :key="column.day"
            class="stats-day-column"
            type="button"
            :data-stats-day="column.day"
            aria-controls="stats-detail"
            :aria-pressed="String(column.pressed)"
            :aria-current="column.current ? 'date' : null"
            :title="column.label"
            :aria-label="column.label"
            @click="selectDay(column.day)"
          >
            <span class="stats-day-value">{{ column.value }}</span>
            <span class="stats-day-plot">
              <span class="stats-day-fill" :style="{ '--day-height': column.height }"></span>
              <span
                v-if="column.goalHeight !== null"
                class="stats-day-goal"
                :style="{ '--goal-height': column.goalHeight }"
                aria-hidden="true"
              ></span>
            </span>
            <span class="stats-day-name">{{ column.name }}</span>
          </button>
        </div>
      </div>
    </section>

    <section id="stats-detail" class="stats-breakdown" aria-labelledby="stats-detail-title">
      <header class="stats-chart-heading">
        <h3 id="stats-detail-title" aria-live="polite">{{ breakdown.title }}</h3>
        <button
          class="side-text-button stats-all"
          type="button"
          data-stats-all
          :hidden="!state.selectedDay"
          @click="showAll"
        >
          기간 전체
        </button>
      </header>
      <div class="stats-breakdown-grid">
        <section aria-labelledby="stats-subject-title">
          <h4 id="stats-subject-title">과목별 순공</h4>
          <div class="stats-by-subject">
            <dl v-if="breakdown.subjects.length" class="stats-rows">
              <div v-for="row in breakdown.subjects" :key="row.label" class="stats-row">
                <dt>{{ row.label }}</dt>
                <dd>
                  <span class="stats-row-track" aria-hidden="true"
                    ><span :style="{ '--stats-share': row.share }"></span></span
                  ><strong>{{ row.duration }}</strong>
                </dd>
              </div>
            </dl>
            <p v-else class="journal-empty">{{ breakdown.empty }}</p>
          </div>
        </section>
        <section aria-labelledby="stats-time-title">
          <header class="stats-chart-heading">
            <h4 id="stats-time-title">시간대별 순공</h4>
            <span class="stats-clock-note" :title="SERVICE_TIME_ZONE">시작 시각 기준</span>
          </header>
          <div class="stats-by-time">
            <dl class="stats-rows">
              <div v-for="row in breakdown.times" :key="row.label" class="stats-row">
                <dt>{{ row.label }}</dt>
                <dd>
                  <span class="stats-row-track" aria-hidden="true"
                    ><span :style="{ '--stats-share': row.share }"></span></span
                  ><strong>{{ row.duration }}</strong>
                </dd>
              </div>
            </dl>
          </div>
        </section>
      </div>
    </section>
  </section>
</template>
