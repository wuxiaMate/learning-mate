<script setup>
// 선택 기간의 순공 합계, 일별 차트와 과목·시간대별 상세를 표시하는 패널
import { computed, nextTick, ref, watch } from 'vue'
import { getFocusStatistics } from '@/api/statistics'
import { useApiQuery } from '@/composables/useApiQuery'
import {
  MINUTE,
  SERVICE_TIME_ZONE,
  WEEKDAYS,
  dateRange,
  daysBetween,
  formatClock,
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
import { SUBJECT_COLORS } from '@/lib/subjectColors'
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
const days = computed(() => 1 + daysBetween(range.value.from, range.value.to))
const chartMonth = computed(() =>
  searching.value ? state.rangeMonth || shiftMonth(range.value.from) : range.value.from,
)
/**
 * 1. 선택 기간과 상세 날짜를 통계 조회 키에 포함
 * 2. 366일을 넘는 기간은 표시 월을 지정해 일별 응답 행만 제한
 * 3. 조회 조건이 같으면 이전 키를 재사용해 중복 요청 생략
 */
const query = computed((previous) => {
  const next = {
    ...range.value,
    detailDate: state.selectedDay,
    calendarMonth: days.value > 366 ? chartMonth.value : undefined,
  }
  return previous?.from === next.from &&
    previous.to === next.to &&
    previous.detailDate === next.detailDate &&
    previous.calendarMonth === next.calendarMonth
    ? previous
    : next
})
const { data, loading, error, refresh } = useApiQuery(
  query,
  getFocusStatistics,
  '순공 통계를 불러오지 못했어요.',
)
/**
 * 1. 요청 기간·선택일·표시 월과 일치하는 응답이 올 때까지 현재 표시 데이터 유지
 * 2. 새 응답이 도착하면 차트 종류와 월을 응답 데이터와 함께 갱신
 */
const displayedStatistics = computed((previous) => {
  const response = data.value
  const request = query.value
  if (
    !response ||
    response.from !== request.from ||
    response.to !== request.to ||
    (response.calendarMonth ?? null) !== (request.calendarMonth ?? null) ||
    (response.breakdown?.date ?? null) !== (request.detailDate ?? null)
  ) {
    return previous
  }
  return { ...response, period: state.period, chartMonth: chartMonth.value }
})
const displayedRange = computed(() => displayedStatistics.value ?? range.value)
const displayedPeriod = computed(() => displayedStatistics.value?.period ?? state.period)
const displayedMonth = computed(() => displayedStatistics.value?.chartMonth ?? chartMonth.value)
const displayedDays = computed(
  () => 1 + daysBetween(displayedRange.value.from, displayedRange.value.to),
)
const displayedDetailDate = computed(() => displayedStatistics.value?.breakdown?.date)
const daily = computed(() => new Map(displayedStatistics.value?.days.map((day) => [day.date, day])))

/**
 * 1. 선택일을 우선 사용하고 선택일이 없으면 조회 범위에 맞춘 오늘 날짜 사용
 * 2. 목표가 있는 경우에만 목표 표시, 선택일이 있으면 서버의 달성 상태 추가
 */
const goalNote = computed(() => {
  const { from, to } = displayedRange.value
  const reference = today.value < from ? from : today.value > to ? to : today.value
  const day = displayedDetailDate.value || reference
  const mark = dayMark(day)
  if (mark.goal === null) return ''
  const achievement = displayedDetailDate.value ? (mark.goalAchieved ? ' · 달성' : ' · 미달성') : ''
  return '하루 목표 ' + formatDuration(mark.goal) + achievement
})

const spanLabel = computed(() =>
  intervalLabel(displayedRange.value, today.value, displayedPeriod.value),
)
const total = computed(() =>
  displayedStatistics.value
    ? formatDuration(displayedStatistics.value.totalFocusSeconds * 1000)
    : '–',
)
const nextDisabled = computed(
  () => !searching.value && range.value.from >= bounds(today.value, state.period).from,
)

const showCalendar = computed(() => displayedPeriod.value === 'month' || displayedDays.value > 7)
const chartTitle = computed(() =>
  showCalendar.value
    ? '월간 잔디'
    : displayedPeriod.value === 'week'
      ? '요일별 순공'
      : '날짜별 순공',
)
const monthNav = computed(() => ({
  hidden: !searching.value || !showCalendar.value,
  label: monthFormatter.format(localDate(displayedMonth.value)),
  previousDisabled: chartMonth.value <= shiftMonth(range.value.from),
  nextDisabled: chartMonth.value >= shiftMonth(range.value.to),
}))

/**
 * 1. 서버가 반환한 순공과 목표 초를 화면 표시 단위로 변환
 * 2. 달성률이 제공된 날에만 접근성 레이블에 달성률 추가
 * 3. 오늘 여부, 서버 달성 여부와 날짜 선택 상태 반환
 */
function dayMark(day) {
  const row = daily.value.get(day)
  const duration = (row?.focusSeconds ?? 0) * 1000
  let label = longDayFormatter.format(localDate(day)) + ', 순공 ' + formatDuration(duration)
  const current = day === today.value
  const goal = row?.goalSeconds == null ? null : row.goalSeconds * 1000
  if (row?.achievementPercent != null) {
    label += ', 하루 목표의 ' + row.achievementPercent + '%'
  }
  return {
    day,
    duration,
    goal,
    label,
    current,
    goalAchieved: row?.goalAchieved,
    pressed: day === state.selectedDay,
  }
}

/**
 * 1. 기록이 있는 날짜의 순공과 목표로 세로축 범위 설정
 * 2. 기록이 없는 날은 날짜만 표시하고, 기록이 있으면 순공 값·막대·목표선 계산
 */
const dailyChart = computed(() => {
  const marks = dateRange(displayedRange.value.from, displayedDays.value).map(dayMark)
  const peak = Math.max(
    1,
    ...marks.map(({ goal, duration }) => (duration ? Math.max(goal ?? 0, duration) : 0)),
  )
  return {
    style: { '--day-columns': marks.length },
    columns: marks.map((mark, index) => ({
      ...mark,
      // 좁은 막대 칸에서도 한 줄로 보이도록 '시:분'으로 줄여 쓴다. 전체 표기는 aria-label·title에 있다.
      value: mark.duration ? formatClock(mark.duration) : '',
      height: (100 * mark.duration) / peak + '%',
      goalHeight: mark.duration && mark.goal !== null ? (100 * mark.goal) / peak + '%' : null,
      name:
        displayedPeriod.value === 'week'
          ? WEEKDAYS[index]
          : Number(mark.day.slice(5, 7)) + '/' + Number(mark.day.slice(8)),
    })),
  }
})

/**
 * 1. 표시 월의 시작 요일과 일수를 계산하고 조회 범위 밖의 날짜는 빈 칸 처리
 * 2. 날짜별 순공을 30분 단위로 나눠 잔디 강도로 변환
 */
const heatmap = computed(() => {
  const month = displayedMonth.value
  const padding = (localDate(month).getDay() + 6) % 7
  const length = localDate(shiftDate(shiftMonth(month, 1), -1)).getDate()
  const cells = dateRange(month, length).map((day) => {
    if (day < displayedRange.value.from || day > displayedRange.value.to)
      return { day, blank: true }
    const mark = dayMark(day)
    return {
      ...mark,
      text: String(Number(day.slice(-2))),
      level: Math.min(4, Math.ceil(mark.duration / (30 * MINUTE))),
    }
  })
  return { padding, cells }
})

const BUCKET_LABELS = {
  0: '심야 00–06시',
  6: '오전 06–12시',
  12: '오후 12–18시',
  18: '저녁 18–24시',
}
const detailTitle = computed(() =>
  displayedDetailDate.value
    ? longDayFormatter.format(localDate(displayedDetailDate.value))
    : '기간 전체',
)
/**
 * 1. 현재 표시 중인 응답에서 과목·시간대별 상세 구성
 * 2. 상세 순공을 분모로 과목·시간대별 비중을 구하고 순공이 0인 경우 0% 적용
 * 3. 과목 색상과 실제 시간대 레이블을 포함해 상세 행 반환
 */
const breakdown = computed(() => {
  const detail = displayedStatistics.value?.breakdown
  if (!detail) return null
  const sum = detail.focusSeconds
  const row = (seconds) => ({
    duration: formatDuration(seconds * 1000),
    share: (sum ? (100 * seconds) / sum : 0) + '%',
  })
  return {
    empty: detail.date ? '이날 수련 기록이 없어요.' : '이 기간에 수련 기록이 없어요.',
    subjects: detail.subjects.map((subject) => ({
      ...row(subject.focusSeconds),
      key: subject.subjectId ?? 'no-subject',
      label: subject.name,
      color: SUBJECT_COLORS[subject.colorKey]?.swatch,
    })),
    times: detail.timeBuckets.map((bucket) => ({
      ...row(bucket.focusSeconds),
      label: BUCKET_LABELS[bucket.fromHour],
    })),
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
    <!-- 기간 선택 줄을 위에 두고 아래 줄에 기간과 합계를 한 줄로 보여준다. -->
    <div class="stats-overview">
      <div class="stats-summary" aria-live="polite" aria-atomic="true">
        <p class="stats-span">{{ spanLabel }}</p>
        <p class="stats-total">
          <strong>{{ total }}</strong>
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

    <p v-if="error" class="journal-empty" role="alert">
      {{ error }}
      <button class="side-text-button" type="button" @click="refresh">다시 불러오기</button>
    </p>
    <p v-else-if="loading && !displayedStatistics" class="journal-empty" role="status">
      순공 통계를 불러오는 중이에요.
    </p>
    <p v-if="displayedStatistics" class="hint">
      순공은 공부한 시간 그대로, 내공은 수련을 마친 날에 쌓여요
    </p>
    <section
      v-if="displayedStatistics"
      class="stats-trend"
      aria-labelledby="stats-chart-title"
      :aria-busy="loading"
    >
      <header class="stats-chart-heading">
        <h3 id="stats-chart-title">{{ chartTitle }}</h3>
        <small v-if="!showCalendar" class="stats-unit-note">시:분</small>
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
              <span
                v-if="column.duration"
                class="stats-day-fill"
                :style="{ '--day-height': column.height }"
              ></span>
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

    <section
      v-if="displayedStatistics"
      id="stats-detail"
      class="stats-breakdown"
      aria-labelledby="stats-detail-title"
      :aria-busy="loading"
    >
      <header class="stats-chart-heading">
        <h3 id="stats-detail-title" aria-live="polite">{{ detailTitle }}</h3>
        <button
          class="side-text-button stats-all"
          type="button"
          data-stats-all
          :style="{ visibility: state.selectedDay ? 'visible' : 'hidden' }"
          @click="showAll"
        >
          기간 전체
        </button>
      </header>
      <div v-if="breakdown" class="stats-breakdown-grid">
        <section aria-labelledby="stats-subject-title">
          <h4 id="stats-subject-title">과목별 순공</h4>
          <div class="stats-by-subject">
            <dl v-if="breakdown.subjects.length" class="stats-rows">
              <div v-for="row in breakdown.subjects" :key="row.key" class="stats-row">
                <dt>{{ row.label }}</dt>
                <dd>
                  <span class="stats-row-track" aria-hidden="true"
                    ><span
                      :style="{ '--stats-share': row.share, backgroundColor: row.color }"
                    ></span></span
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
            <span class="stats-clock-note" :title="SERVICE_TIME_ZONE">실제 공부한 시간대 기준</span>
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
