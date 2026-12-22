<script setup>
// 일정 첫 화면에서 제목 양쪽 화살표로 수련 현황 → 오늘의 계획 → 다가오는 시험을 오가요.
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { getTodayFocus } from '@/api/statistics'
import { useApiQuery } from '@/composables/useApiQuery'
import { usePlansForDate } from '@/composables/usePlansForDate'
import { dayFormatter, daysBetween, formatDuration, localDate, MINUTE } from '@/lib/dates'
import { planFocusLabel, scheduleDate } from '@/lib/plans'
import { SOLAR_TERM_BONUS, solarTermOn } from '@/lib/solarTerms'
import { useExamStore } from '@/stores/exams'
import { useGrowthStore } from '@/stores/growth'
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'

const growth = useGrowthStore()
const exams = useExamStore()
const journal = useJournalStore()
const training = useTrainingStore()
const yard = useYardStore()

const PAGES = [
  { title: '수련 현황', id: 'journal-overview' },
  { title: '오늘의 계획', id: 'yard-board-today' },
  { title: '다가오는 시험', id: 'yard-board-exams' },
]

const clock = ref(Date.now())
const clockTimer = window.setInterval(() => (clock.value = Date.now()), 15_000)
onBeforeUnmount(() => window.clearInterval(clockTimer))
const clockFormatter = new Intl.DateTimeFormat('ko-KR', {
  timeZone: 'Asia/Seoul',
  month: 'numeric',
  day: 'numeric',
  weekday: 'short',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
})
const clockLabel = computed(() => {
  const parts = Object.fromEntries(
    clockFormatter.formatToParts(clock.value).map(({ type, value }) => [type, value]),
  )
  return `${parts.month}.${parts.day} (${parts.weekday}) ${parts.hour}:${parts.minute}`
})
watch(
  () => journal.focusToday(),
  () => growth.refresh(),
)
/** 1. 서버가 보상에 쓰는 오늘 절기 사용, 조회 전이거나 날짜가 다르면 계산값으로 표시 */
const solarTerm = computed(() => {
  const today = journal.focusToday()
  return growth.summary?.date === today ? growth.summary.solarTerm : solarTermOn(today)
})

const previous = ref(null)
const next = ref(null)

const overview = computed(() =>
  journal.overview(training.session, training.elapsed, growth.summary?.streakDays ?? null),
)
/** 1. 한국 날짜, 적용 목표 또는 수련 결과 변경 시 확정 순공 재조회 */
const focusQuery = computed(() => [journal.focusToday(), journal.todayGoalMinutes, training.result])
const {
  data: todayFocus,
  loading: loadingTodayFocus,
  error: todayFocusError,
  refresh: refreshTodayFocus,
} = useApiQuery(focusQuery, (_, signal) => getTodayFocus(signal), '오늘 순공을 불러오지 못했어요.')
/**
 * 1. 서버 응답 날짜가 현재 한국 날짜와 일치하는 경우에만 오늘 값 사용
 * 2. 순공과 목표를 화면 표시 단위로 변환하고 서버 달성 상태에 따라 남은 시간 또는 달성 문구 선택
 */
const todayStatus = computed(() => {
  const day = todayFocus.value
  if (day?.date !== journal.focusToday()) return null
  const duration = day.focusSeconds * 1000
  const goal = day.goalSeconds * 1000
  const remaining = day.goalAchieved
    ? '오늘 목표 달성'
    : '목표까지 ' + formatDuration(Math.ceil((goal - duration) / MINUTE) * MINUTE)
  return {
    duration,
    goal,
    remaining,
    percent: day.achievementPercent,
    goalLabel: '오늘 목표 ' + formatDuration(goal),
  }
})
const progressText = computed(() =>
  todayStatus.value
    ? [
        formatDuration(todayStatus.value.duration),
        todayStatus.value.goalLabel,
        todayStatus.value.remaining,
      ].join(' / ')
    : '',
)

const now = ref(Date.now())
const planDay = computed(() => (yard.boardIndex === 1 ? scheduleDate(now.value) : null))
const { plans, loading, error, refresh } = usePlansForDate(planDay)
const today = computed(() => plans.value.filter((plan) => Date.parse(plan.endsAt) > now.value))

watch(
  () => yard.boardIndex,
  (index, _, onCleanup) => {
    if (index !== 1) return
    now.value = Date.now()
    const timer = window.setInterval(() => (now.value = Date.now()), 1000)
    onCleanup(() => window.clearInterval(timer))
  },
  { immediate: true },
)

watch(
  () => yard.panel.open,
  (open) => {
    if (!open && ['schedule', 'schedule-day'].includes(yard.panel.name) && planDay.value) {
      refresh()
    }
  },
)

const upcoming = computed(() => {
  const day = journal.focusToday()
  return exams.items
    .filter((exam) => exam.examDate >= day)
    .sort((a, b) => a.examDate.localeCompare(b.examDate) || a.id.localeCompare(b.id))
    .map((exam) => {
      const days = daysBetween(day, exam.examDate)
      return {
        ...exam,
        label: days ? 'D-' + days : 'D-Day',
        title: dayFormatter.format(localDate(exam.examDate)),
        aria: days ? days + '일 남음' : '오늘 시험',
      }
    })
})

function preparePlan(plan, trigger) {
  trigger.focus({ preventScroll: true })
  yard.openPanel('prepare', { plan })
}

function adjacent(delta) {
  return PAGES[yard.boardIndex + delta]
}

async function turn(step) {
  if (!adjacent(step)) return
  yard.boardIndex += step
  await nextTick()
  // 끝 화면에 닿아 누른 화살표가 꺼지면 반대쪽 화살표로 초점을 옮겨요.
  if (!adjacent(step)) (step === 1 ? previous : next).value?.focus({ preventScroll: true })
}
</script>

<template>
  <aside
    class="yard-plan-board"
    :class="{ 'solar-term-day': solarTerm }"
    aria-labelledby="yard-board-title"
  >
    <div class="yard-board-heading">
      <button
        ref="previous"
        type="button"
        class="yard-board-arrow"
        data-yard-board-step="-1"
        :aria-label="adjacent(-1) ? adjacent(-1).title + ' 보기' : '이전 화면'"
        :aria-controls="adjacent(-1)?.id"
        :disabled="!adjacent(-1)"
        @click="turn(-1)"
      >
        ‹
      </button>
      <h2 id="yard-board-title" aria-live="polite">{{ PAGES[yard.boardIndex].title }}</h2>
      <button
        ref="next"
        type="button"
        class="yard-board-arrow"
        data-yard-board-step="1"
        :aria-label="adjacent(1) ? adjacent(1).title + ' 보기' : '다음 화면'"
        :aria-controls="adjacent(1)?.id"
        :disabled="!adjacent(1)"
        @click="turn(1)"
      >
        ›
      </button>
    </div>

    <div id="journal-overview" class="status-today" :hidden="yard.boardIndex !== 0">
      <div class="status-today-heading">
        <label v-if="todayStatus" class="status-today-title" for="journal-focus-progress">
          오늘 순공
        </label>
        <span v-else class="status-today-title">오늘 순공</span>
        <span v-if="growth.summary" class="today-power">
          오늘 내공 {{ growth.summary.todayPower.toLocaleString() }}
        </span>
        <time class="status-clock" :datetime="new Date(clock).toISOString()">
          {{ clockLabel }}<b v-if="solarTerm" class="solar-term-name"> ({{ solarTerm }})</b>
        </time>
      </div>
      <div v-if="todayStatus" class="status-today-values">
        <strong id="status-today-duration">{{ formatDuration(todayStatus.duration) }}</strong>
        <span id="status-goal-notice">{{ todayStatus.remaining }}</span>
      </div>
      <p v-if="todayFocusError" class="board-empty" role="alert">
        {{ todayFocusError }}
        <button class="side-text-button" type="button" @click="refreshTodayFocus">
          다시 불러오기
        </button>
      </p>
      <p v-else-if="loadingTodayFocus && !todayStatus" class="board-empty" role="status">
        오늘 순공을 불러오는 중이에요.
      </p>
      <p v-if="solarTerm" class="solar-term-bonus" role="note">
        {{ solarTerm }} 수련 · 수련 내공 {{ SOLAR_TERM_BONUS }}배 (퀘스트 제외)
      </p>
      <div v-if="todayStatus" class="status-progress-line">
        <progress
          id="journal-focus-progress"
          :max="todayStatus.goal"
          :value="Math.min(todayStatus.duration, todayStatus.goal)"
          :title="todayStatus.goalLabel"
          :aria-valuetext="progressText"
        ></progress>
        <span class="status-goal-percent">{{ todayStatus.percent }}%</span>
      </div>
      <dl id="status-totals" class="status-totals">
        <div v-for="[label, value] in overview.totals" :key="label">
          <dt>{{ label }}</dt>
          <dd>{{ value }}</dd>
        </div>
      </dl>
    </div>

    <div id="yard-board-today" class="yard-plan-list" :hidden="yard.boardIndex !== 1">
      <ul v-if="today.length" class="plan-task-list" :style="{ '--plan-rows': today.length }">
        <li v-for="plan in today" :key="plan.id">
          <button class="plan-task" type="button" @click="preparePlan(plan, $event.currentTarget)">
            <time :datetime="plan.startsAt">{{ plan.date < planDay ? '00:00' : plan.time }}</time>
            <strong :title="plan.name">{{ plan.name }}</strong>
            <span>{{ planFocusLabel(plan, journal.planFocusDuration(plan.id)) }}</span>
          </button>
        </li>
      </ul>
      <p v-else-if="loading" class="board-empty" role="status">계획을 불러오는 중이에요.</p>
      <template v-else-if="error">
        <p class="board-empty" role="alert">{{ error }}</p>
        <button class="quiet-button" type="button" @click="refresh">다시 불러오기</button>
      </template>
      <p v-else class="board-empty">오늘 남은 일정이 없어요.</p>
    </div>

    <div id="yard-board-exams" class="yard-exam-list" :hidden="yard.boardIndex !== 2">
      <ul v-if="upcoming.length" class="plan-task-list">
        <li v-for="exam in upcoming" :key="exam.id" class="yard-exam-row">
          <strong>{{ exam.name }}</strong>
          <time :datetime="exam.examDate" :title="exam.title" :aria-label="exam.aria">{{
            exam.label
          }}</time>
        </li>
      </ul>
      <p v-else-if="exams.loading" class="board-empty" role="status">시험을 불러오는 중이에요.</p>
      <p v-else-if="exams.error" class="board-empty" role="alert">{{ exams.error }}</p>
      <p v-else class="board-empty">다가오는 시험이 없어요.</p>
    </div>
    <span v-if="solarTerm" class="solar-term-seal" aria-hidden="true">{{ solarTerm }}</span>
  </aside>
</template>
