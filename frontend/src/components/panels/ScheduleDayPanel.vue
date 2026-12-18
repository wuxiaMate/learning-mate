<script setup>
// 주간표에서 고른 하루의 일정만 색상 카드로 크게 보여 주고, 카드를 누르면 수정한다.
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { formatDuration, localDate, longDayFormatter, shiftDate } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { PLAN_COLORS, planFocusLabel, planTimeLabel, scheduleDate } from '@/lib/plans'
import { useWeekSchedule } from '@/composables/useWeekSchedule'
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import ScheduleEditorDialog from './ScheduleEditorDialog.vue'

defineProps(PANEL_PROPS)

const journal = useJournalStore()
const training = useTrainingStore()
const yard = useYardStore()

const editorDialog = ref(null)
const status = ref('')
const skippedDates = ref([])
const now = ref(Date.now())
let timer

const day = computed(() => yard.schedule.selectedDate)
const { plans, loading, error, refresh, entriesOn, removePlan } = useWeekSchedule(day)
const dayLabel = computed(() => longDayFormatter.format(localDate(day.value)))
const isToday = computed(() => day.value === scheduleDate(now.value))
const entries = computed(() => entriesOn(day.value))

/**
 * 계획 진행 상태
 * 1. 진행 중인 수련과 연결된 계획이면 '수련 중'
 * 2. 끝 시각이 지났으면 '지난 일정', 시작 후 끝 전이면 '현재 일정'
 * 3. 그 외 '예정'
 */
function planState(plan) {
  if (plan.active || training.session?.planId === plan.id) return '수련 중'
  if (now.value >= Date.parse(plan.endsAt)) return '지난 일정'
  return now.value >= Date.parse(plan.startsAt) ? '현재 일정' : '예정'
}

function cardStyle(item) {
  const color = PLAN_COLORS[item.colorKey]
  return {
    '--day-card-background': color?.background,
    '--day-card-accent': color?.accent,
  }
}

// ------------------------------------------------------------
// 1. 날짜 이동
// ------------------------------------------------------------

function step(days) {
  yard.schedule.selectedDate = shiftDate(day.value, days)
  status.value = ''
  skippedDates.value = []
}

// ------------------------------------------------------------
// 2. 계획 추가·수정
// ------------------------------------------------------------

function openEditor(plan) {
  status.value = ''
  skippedDates.value = []
  editorDialog.value?.open(plan, day.value)
}

/**
 * 계획 저장 완료 처리
 * 1. 다른 날짜로 옮겨 저장했으면 그 날짜로 화면 전환
 * 2. 저장 안내와 반복 중 겹쳐서 건너뛴 날짜 표시
 * 3. 주간 일정 재조회
 */
async function onSaved(result) {
  yard.schedule.selectedDate = result.date ?? day.value
  status.value = '계획을 저장했어요.'
  skippedDates.value = result.skippedDates ?? []
  await refresh()
}

function onRemoved(series) {
  status.value = series ? '이후 반복 일정을 삭제했어요.' : '계획을 삭제했어요.'
}

onMounted(() => {
  timer = setInterval(() => (now.value = Date.now()), 1000)
})
onBeforeUnmount(() => clearInterval(timer))
</script>

<template>
  <section id="schedule-day" class="side-data schedule-day">
    <div class="journal-date-nav schedule-day-nav">
      <button type="button" data-day-step="-1" aria-label="전날" @click="step(-1)">‹</button>
      <strong id="schedule-day-label" aria-live="polite">
        {{ dayLabel }}<small v-if="isToday"> 오늘</small>
      </strong>
      <button type="button" data-day-step="1" aria-label="다음 날" @click="step(1)">›</button>
    </div>
    <button
      type="button"
      class="primary schedule-add"
      data-autofocus
      :disabled="loading || Boolean(error)"
      @click="openEditor(null)"
    >
      + 이 날 계획 추가
    </button>

    <p v-if="loading && !entries.length" class="journal-empty" role="status">
      일정을 불러오는 중이에요.
    </p>
    <div v-if="error" class="schedule-error">
      <p class="hint" role="alert">{{ error }}</p>
      <button class="side-text-button" type="button" @click="refresh()">다시 불러오기</button>
    </div>
    <ul v-if="entries.length" class="day-cards">
      <li v-for="{ item } in entries" :key="item.id">
        <div v-if="item.unplanned" class="day-card day-card-record">
          <span class="day-card-top">
            <time :datetime="item.startsAt">{{ planTimeLabel(item.startsAt, item.endsAt) }}</time>
            <span class="day-card-state">{{ planState(item) }}</span>
          </span>
          <strong>{{ item.name }}</strong>
          <span class="day-card-meta">
            {{
              item.deletedPlanTitle ? `삭제된 계획 · ${item.deletedPlanTitle}` : '계획 없이 한 수련'
            }}
          </span>
          <span class="day-card-focus">순공 {{ formatDuration(item.focusSeconds * 1000) }}</span>
        </div>
        <button
          v-else
          class="day-card"
          type="button"
          :data-schedule-edit="item.id"
          :style="cardStyle(item)"
          @click="openEditor(item)"
        >
          <span class="day-card-top">
            <time :datetime="item.startsAt">{{ planTimeLabel(item.startsAt, item.endsAt) }}</time>
            <span class="day-card-state">{{ planState(item) }}</span>
          </span>
          <strong>{{ item.name }}</strong>
          <span v-if="item.subject || item.examName" class="day-card-meta">
            {{ [item.subject, item.examName].filter(Boolean).join(' / ') }}
          </span>
          <span class="day-card-focus">
            {{ planFocusLabel(item, journal.planFocusDuration(item.id)) }}
          </span>
          <small v-if="item.pushed" class="day-card-meta">수련 때문에 밀렸어요</small>
        </button>
      </li>
    </ul>
    <p v-else-if="!loading && !error" class="journal-empty day-empty">잡힌 일정이 없어요.</p>

    <p class="hint journal-schedule-status" role="status">{{ status }}</p>
    <details v-if="skippedDates.length" class="hint">
      <summary>겹쳐서 건너뛴 날짜 {{ skippedDates.length }}개</summary>
      <p>{{ skippedDates.join(', ') }}</p>
    </details>
    <ScheduleEditorDialog
      ref="editorDialog"
      :week-plans="plans"
      :remove-plan="removePlan"
      @saved="onSaved"
      @removed="onRemoved"
    />
  </section>
</template>
