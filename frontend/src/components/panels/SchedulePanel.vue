<script setup>
// 수련 일정: 왼쪽 주간표, 오른쪽 선택한 날의 일정. 빈칸에 마우스를 올리거나 초점을 옮기면 +가 보여요.
import { computed, nextTick, onMounted, ref } from 'vue'
import {
  WEEKDAYS,
  dateKey,
  dateRange,
  dayFormatter,
  endMinutes,
  formatTime,
  localDate,
  longDayFormatter,
  shiftDate,
  startOfWeek,
  timeMinutes,
} from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import ScheduleEditor from './ScheduleEditor.vue'

defineProps(PANEL_PROPS)

const journal = useJournalStore()
const training = useTrainingStore()
const yard = useYardStore()

const weekTable = ref(null)
const table = ref(null)
const dailyList = ref(null)
const editor = ref(null)
const status = ref('')

const selected = computed(() => yard.schedule.selectedDate)
const dates = computed(() => dateRange(startOfWeek(selected.value), 7))
const rangeLabel = computed(
  () =>
    dayFormatter.format(localDate(dates.value[0])) +
    ' ~ ' +
    dayFormatter.format(localDate(dates.value.at(-1))),
)
const dayLabel = computed(() => longDayFormatter.format(localDate(selected.value)))
const today = computed(() => dateKey())

const columns = computed(() =>
  dates.value.map((day) =>
    journal.dayPlans(day).map((plan) => ({
      plan,
      start: timeMinutes(plan.time),
      end: endMinutes(journal.planEnd(plan)),
    })),
  ),
)

const hours = computed(() =>
  Array.from({ length: 24 }, (_, hour) => {
    const start = hour * 60
    const end = start + 60
    return {
      start,
      label: formatTime(start),
      cells: dates.value.map((day, index) => ({
        day,
        booked: columns.value[index]
          .filter((entry) => entry.start < end && entry.end > start)
          .map((entry) => ({ ...entry, continues: entry.start < start })),
      })),
    }
  }),
)

const entries = computed(() =>
  journal.dayPlans(selected.value).map((plan) => ({
    plan,
    end: journal.planEnd(plan),
    notes: [plan.subject, journal.examName(plan.exam, plan.examName)].filter(Boolean).join(' / '),
    state: journal.planStatus(plan, training.session?.planId),
  })),
)

function weekdayLabel(day, index) {
  return WEEKDAYS[index] + ' ' + day.slice(-5).replace('-', '/')
}

function addLabel(day, time) {
  return longDayFormatter.format(localDate(day)) + ' ' + time + ' 계획 추가'
}

async function focusSelectedDay() {
  await nextTick()
  table.value?.querySelector('.side-week-day[aria-pressed="true"]')?.focus({ preventScroll: true })
}

function closeEditor(message = '') {
  editor.value = null
  status.value = message
}

function selectDate(day, planId) {
  yard.schedule.selectedDate = day
  closeEditor()
  nextTick(() => {
    if (planId) {
      dailyList.value?.querySelector('[data-schedule-edit="' + CSS.escape(planId) + '"]')?.focus()
    } else {
      focusSelectedDay()
    }
  })
}

function step(weeks) {
  yard.schedule.selectedDate = shiftDate(selected.value, weeks * 7)
  closeEditor()
}

function goToday() {
  yard.schedule.selectedDate = dateKey()
  closeEditor()
}

function openEditor(plan, date, time) {
  yard.schedule.selectedDate = plan?.date ?? date
  status.value = ''
  editor.value = { plan, date: plan?.date ?? date, time: time ?? '', id: Date.now() }
}

function onSaved(plan) {
  yard.schedule.selectedDate = plan.date
  closeEditor('계획을 저장했어요.')
  focusSelectedDay()
}

function onDeleted() {
  closeEditor('계획을 삭제했어요.')
  focusSelectedDay()
}

function onCancel() {
  closeEditor()
  focusSelectedDay()
}

// 처음 열면 첫 계획이나 오전 9시가 보이도록 주간표를 내려 둬요.
onMounted(async () => {
  await nextTick()
  const grid = table.value
  if (!grid || !weekTable.value) return
  const firstPlanRow = grid.querySelector('.side-week-plan')?.closest('tr')
  const morningRow = grid.tBodies[0].rows[9]
  const firstRow =
    firstPlanRow && firstPlanRow.rowIndex < morningRow.rowIndex ? firstPlanRow : morningRow
  weekTable.value.scrollTop = firstRow.offsetTop - grid.tHead.offsetHeight
})
</script>

<template>
  <section id="journal-schedule" class="side-data">
    <div class="journal-date-nav">
      <button type="button" data-journal-step="-1" aria-label="이전 주" @click="step(-1)">‹</button>
      <strong id="journal-date-label" aria-live="polite">{{ rangeLabel }}</strong>
      <button type="button" data-journal-step="1" aria-label="다음 주" @click="step(1)">›</button>
      <button type="button" data-journal-today @click="goToday">오늘</button>
    </div>
    <div class="journal-week-layout">
      <div
        ref="weekTable"
        class="journal-week-table"
        tabindex="0"
        role="region"
        aria-label="주간 계획표"
      >
        <table ref="table" class="side-week-grid">
          <thead>
            <tr>
              <th class="side-week-label" scope="col">시간</th>
              <th v-for="(day, index) in dates" :key="day" scope="col">
                <button
                  class="side-week-day"
                  type="button"
                  :data-journal-date="day"
                  :aria-pressed="String(day === selected)"
                  :aria-current="day === today ? 'date' : null"
                  @click="selectDate(day)"
                >
                  {{ weekdayLabel(day, index) }}
                </button>
              </th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="hour in hours" :key="hour.start">
              <th class="side-week-hour" scope="row">{{ hour.label }}</th>
              <td
                v-for="cell in hour.cells"
                :key="cell.day"
                :class="{ 'side-week-selected': cell.day === selected }"
              >
                <button
                  v-for="entry in cell.booked"
                  :key="entry.plan.id"
                  class="side-week-plan"
                  :class="{ 'side-week-continuation': entry.continues }"
                  type="button"
                  :data-journal-date="cell.day"
                  :data-journal-plan="entry.plan.id"
                  :title="`${entry.plan.name} (${entry.plan.time}–${journal.planEnd(entry.plan)})`"
                  :aria-label="entry.continues ? entry.plan.name + ' 계속' : null"
                  @click="selectDate(cell.day, entry.plan.id)"
                >
                  <template v-if="!entry.continues"
                    >{{ entry.plan.name }}<small>{{ entry.plan.time }}</small></template
                  >
                </button>
                <button
                  v-if="!cell.booked.length"
                  class="side-week-add"
                  type="button"
                  :data-schedule-add="cell.day"
                  :data-time="hour.label"
                  :aria-label="addLabel(cell.day, hour.label)"
                  @click="openEditor(null, cell.day, hour.label)"
                >
                  +
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <section class="journal-daily" aria-labelledby="journal-day-label">
        <h3 id="journal-day-label" aria-live="polite">{{ dayLabel }}</h3>
        <div id="journal-schedule-list" ref="dailyList" :hidden="Boolean(editor)">
          <ul v-if="entries.length" class="plan-task-list">
            <li v-for="entry in entries" :key="entry.plan.id">
              <button
                class="plan-task"
                type="button"
                :data-schedule-edit="entry.plan.id"
                @click="openEditor(entry.plan)"
              >
                <time :datetime="entry.plan.time">{{ entry.plan.time }}–{{ entry.end }}</time>
                <strong>{{ entry.plan.name }}</strong>
                <span>{{ entry.plan.minutes }}분</span>
                <small>{{ entry.notes }}</small>
                <span class="side-plan-state">{{ entry.state }}</span>
              </button>
            </li>
          </ul>
          <p v-else class="journal-empty">잡힌 일정이 없어요.</p>
        </div>
        <div class="journal-editor" :hidden="!editor">
          <ScheduleEditor
            v-if="editor"
            :key="editor.id"
            :plan="editor.plan"
            :date="editor.date"
            :time="editor.time"
            @cancel="onCancel"
            @saved="onSaved"
            @deleted="onDeleted"
            @delete-failed="status = '계획을 삭제하지 못했어요. 다시 시도해 주세요.'"
          />
        </div>
        <p class="hint journal-schedule-status" role="status">{{ status }}</p>
      </section>
    </div>
  </section>
</template>
