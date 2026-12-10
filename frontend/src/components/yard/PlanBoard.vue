<script setup>
// 오른쪽 위 두루마리: 제목 양쪽 화살표로 수련 현황 → 오늘의 계획 → 다가오는 시험을 오가요.
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { usePlansForDate } from '@/composables/usePlansForDate'
import { dayFormatter, daysBetween, formatDuration, localDate } from '@/lib/dates'
import { planFocusLabel, scheduleDate } from '@/lib/plans'
import { SOLAR_TERM_BONUS, solarTermOn } from '@/lib/solarTerms'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'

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
const solarTerm = computed(() => solarTermOn(journal.focusToday()))

const previous = ref(null)
const next = ref(null)

const overview = computed(() => journal.overview(training.session, training.elapsed))
const progressText = computed(() =>
  [
    formatDuration(overview.value.duration),
    overview.value.goalLabel,
    overview.value.remaining,
  ].join(' / '),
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
    if (!open && yard.panel.name === 'schedule' && planDay.value) refresh()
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
        <label
          v-if="overview.goal !== null"
          class="status-today-title"
          for="journal-focus-progress"
        >
          오늘 순공
        </label>
        <span v-else class="status-today-title">오늘 순공</span>
        <time class="status-clock" :datetime="new Date(clock).toISOString()">
          {{ clockLabel }}<b v-if="solarTerm" class="solar-term-name"> ({{ solarTerm }})</b>
        </time>
      </div>
      <div class="status-today-values">
        <strong id="status-today-duration">{{ formatDuration(overview.duration) }}</strong>
        <span id="status-goal-notice">{{ overview.remaining }}</span>
      </div>
      <p v-if="solarTerm" class="solar-term-bonus" role="note">
        {{ solarTerm }} 수련 · 오늘 쌓는 내공 {{ SOLAR_TERM_BONUS }}배
      </p>
      <div v-if="overview.goal !== null" class="status-progress-line">
        <progress
          id="journal-focus-progress"
          :max="overview.goal"
          :value="Math.min(overview.duration, overview.goal)"
          :title="overview.goalLabel"
          :aria-valuetext="progressText"
        ></progress>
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
          <button class="plan-task" type="button" @click="yard.openPanel('prepare', { plan })">
            <time :datetime="plan.startsAt">{{ plan.date < planDay ? '00:00' : plan.time }}</time>
            <strong :title="plan.name">{{ plan.name }}</strong>
            <span>{{ planFocusLabel(plan, journal.planFocusDuration(plan.id)) }}</span>
          </button>
        </li>
      </ul>
      <p v-else-if="loading" class="journal-empty" role="status">계획을 불러오는 중이에요.</p>
      <template v-else-if="error">
        <p class="journal-empty" role="alert">{{ error }}</p>
        <button class="quiet-button" type="button" @click="refresh">다시 불러오기</button>
      </template>
      <p v-else class="journal-empty">오늘 남은 일정이 없어요.</p>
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
      <p v-else-if="exams.loading" class="journal-empty" role="status">시험을 불러오는 중이에요.</p>
      <p v-else-if="exams.error" class="journal-empty" role="alert">{{ exams.error }}</p>
      <p v-else class="journal-empty">다가오는 시험이 없어요.</p>
    </div>
    <span v-if="solarTerm" class="solar-term-seal" aria-hidden="true">{{ solarTerm }}</span>
  </aside>
</template>
