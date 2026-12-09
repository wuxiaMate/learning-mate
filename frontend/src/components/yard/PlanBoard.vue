<script setup>
// 오른쪽 위 두루마리: 제목 양쪽 화살표로 수련 현황 → 오늘 할 일 → 다가오는 시험을 오가요.
import { computed, nextTick, ref } from 'vue'
import { dateKey, dayFormatter, daysBetween, formatDuration, localDate } from '@/lib/dates'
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
  { title: '오늘 할 일', id: 'yard-board-today' },
  { title: '다가오는 시험', id: 'yard-board-exams' },
]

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

const today = computed(() => journal.dayPlans(dateKey()).filter((plan) => !plan.completed))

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
  <aside class="yard-plan-board" aria-labelledby="yard-board-title">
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
      <label v-if="overview.goal !== null" class="status-today-title" for="journal-focus-progress">
        오늘 순공
      </label>
      <span v-else class="status-today-title">오늘 순공</span>
      <div class="status-today-values">
        <strong id="status-today-duration">{{ formatDuration(overview.duration) }}</strong>
        <span id="status-goal-notice">{{ overview.remaining }}</span>
      </div>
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
      <ul
        class="plan-task-list"
        :style="{ '--plan-rows': Math.max(today.length, 1) }"
        :hidden="!today.length"
      >
        <li v-for="plan in today" :key="plan.id" class="plan-task">
          <time :datetime="plan.time">{{ plan.time }}</time>
          <strong :title="plan.name">{{ plan.name }}</strong>
          <span>{{ plan.minutes }}분</span>
        </li>
      </ul>
      <p class="journal-empty" :hidden="Boolean(today.length)">오늘 잡힌 일정이 없어요.</p>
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
  </aside>
</template>
