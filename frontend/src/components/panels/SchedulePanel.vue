<script setup>
// 한 주의 계획을 색 블록으로만 보여 주고, 날짜를 누르면 하루 일정 화면으로 넘어간다.
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import {
  WEEKDAYS,
  dayFormatter,
  formatTime,
  localDate,
  longDayFormatter,
  shiftDate,
} from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { PLAN_COLORS, planTimeLabel, scheduleDate } from '@/lib/plans'
import { useWeekSchedule } from '@/composables/useWeekSchedule'
import { useYardStore } from '@/stores/yard'
import ScheduleEditorDialog from './ScheduleEditorDialog.vue'

defineProps(PANEL_PROPS)

const yard = useYardStore()

const editorDialog = ref(null)
const status = ref('')
const skippedDates = ref([])
const now = ref(Date.now())
let timer

const selected = computed(() => yard.schedule.selectedDate)
const { dates, plans, loading, error, refresh, entriesOn, removePlan } = useWeekSchedule(selected)
const rangeLabel = computed(
  () =>
    dayFormatter.format(localDate(dates.value[0])) +
    ' ~ ' +
    dayFormatter.format(localDate(dates.value.at(-1))),
)
const today = computed(() => scheduleDate(now.value))
const columns = computed(() => dates.value.map((day) => entriesOn(day)))
const hours = Array.from({ length: 24 }, (_, hour) => formatTime(hour * 60))

/**
 * 색 블록 위치와 색상
 * 1. 하루(1440분) 기준 시작 위치와 길이를 백분율로 변환
 * 2. 계획 색상 키의 진한 색 적용, 계획 없는 수련은 기본 색 사용
 */
function blockStyle(entry) {
  const color = PLAN_COLORS[entry.item.colorKey]
  return {
    top: `${(entry.start / 1440) * 100}%`,
    height: `${((entry.end - entry.start) / 1440) * 100}%`,
    '--schedule-accent': color?.accent,
  }
}

function blockLabel(entry) {
  return `${entry.item.name} (${planTimeLabel(entry.item.startsAt, entry.item.endsAt)})`
}

function dayLabel(day) {
  return longDayFormatter.format(localDate(day)) + ' 일정 보기'
}

// ------------------------------------------------------------
// 1. 주 이동
// ------------------------------------------------------------

function step(weeks) {
  yard.schedule.selectedDate = shiftDate(selected.value, weeks * 7)
  status.value = ''
  skippedDates.value = []
}

function goToday() {
  now.value = Date.now()
  yard.schedule.selectedDate = today.value
  status.value = ''
  skippedDates.value = []
}

// ------------------------------------------------------------
// 2. 하루 일정 화면 열기
// ------------------------------------------------------------

/**
 * 하루 일정 화면 열기
 * 1. 누른 날짜를 선택 날짜로 저장
 * 2. 하루 일정 화면으로 전환 (뒤로 가기로 주간표 복귀)
 */
function openDay(day) {
  yard.schedule.selectedDate = day
  yard.openPanel('schedule-day')
}

// ------------------------------------------------------------
// 3. 계획 추가
// ------------------------------------------------------------

/**
 * 계획 추가 대화상자 열기
 * 1. 보고 있는 주에 오늘이 있으면 오늘, 없으면 선택 날짜를 기본 날짜로 사용
 * 2. 이전 저장 안내와 건너뛴 날짜 목록 초기화
 */
function addPlan() {
  status.value = ''
  skippedDates.value = []
  const day = dates.value.includes(today.value) ? today.value : selected.value
  editorDialog.value?.open(null, day)
}

/**
 * 계획 저장 완료 처리
 * 1. 저장한 날짜를 선택 날짜로 저장
 * 2. 저장 안내와 반복 중 겹쳐서 건너뛴 날짜 표시
 * 3. 같은 주에 머물면 주간 일정 재조회 (주가 바뀌면 자동 조회)
 */
async function onSaved(result) {
  const week = dates.value[0]
  yard.schedule.selectedDate = result.date ?? selected.value
  status.value = '계획을 저장했어요.'
  skippedDates.value = result.skippedDates ?? []
  if (week === dates.value[0]) await refresh()
}

function onRemoved(series) {
  status.value = series ? '이후 반복 일정을 삭제했어요.' : '계획을 삭제했어요.'
}

onMounted(() => {
  timer = setInterval(() => (now.value = Date.now()), 60_000)
})
onBeforeUnmount(() => clearInterval(timer))
</script>

<template>
  <div class="planner-tools">
    <button class="quiet-button" type="button" @click="yard.openPanel('taxonomy')">
      과목 관리
    </button>
    <button
      class="quiet-button"
      type="button"
      @click="yard.openPanel('taxonomy', { tab: 'exams' })"
    >
      시험 일정
    </button>
    <button
      class="primary schedule-agent-button"
      type="button"
      data-open="study-agent"
      @click="yard.openPanel('study-agent')"
    >
      <span aria-hidden="true">✦</span> 학습 에이전트
    </button>
  </div>
  <section id="journal-schedule" class="side-data">
    <div class="journal-date-nav">
      <button type="button" data-journal-step="-1" aria-label="이전 주" @click="step(-1)">‹</button>
      <strong id="journal-date-label" aria-live="polite">{{ rangeLabel }}</strong>
      <button type="button" data-journal-step="1" aria-label="다음 주" @click="step(1)">›</button>
      <button type="button" data-journal-today @click="goToday">오늘</button>
    </div>
    <button
      type="button"
      class="primary schedule-add"
      :disabled="loading || Boolean(error)"
      @click="addPlan"
    >
      + 계획 추가
    </button>
    <div v-if="error" class="schedule-error">
      <p class="hint" role="alert">{{ error }}</p>
      <button class="side-text-button" type="button" @click="refresh()">다시 불러오기</button>
    </div>
    <div class="week-board" role="group" aria-label="주간 계획표" :aria-busy="loading">
      <div class="week-board-head">
        <span class="week-board-corner" aria-hidden="true"></span>
        <button
          v-for="(day, index) in dates"
          :key="day"
          class="week-board-day"
          type="button"
          :data-journal-date="day"
          :aria-label="dayLabel(day)"
          :aria-current="day === today ? 'date' : null"
          @click="openDay(day)"
        >
          <span>{{ WEEKDAYS[index] }}</span>
          <b>{{ Number(day.slice(8)) }}</b>
        </button>
      </div>
      <div class="week-board-body">
        <ol class="week-board-hours" aria-hidden="true">
          <li v-for="hour in hours" :key="hour">{{ hour.slice(0, 2) }}</li>
        </ol>
        <div
          v-for="(day, index) in dates"
          :key="day"
          class="week-board-column"
          :class="{ 'week-board-today': day === today }"
          :data-schedule-day="day"
          aria-hidden="true"
          @click="openDay(day)"
        >
          <span
            v-for="entry in columns[index]"
            :key="entry.item.id"
            class="week-board-block"
            :class="{ 'week-board-unplanned': entry.item.unplanned }"
            :style="blockStyle(entry)"
            :data-journal-plan="entry.item.unplanned ? null : entry.item.id"
            :title="blockLabel(entry)"
          ></span>
        </div>
      </div>
    </div>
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
