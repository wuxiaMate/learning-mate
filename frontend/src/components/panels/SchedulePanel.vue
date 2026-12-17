<script setup>
// 선택 날짜 목록과 주간표가 같은 주의 계획과 편집기를 공유한다.
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { errorMessage } from '@/api/errors'
import { deletePlan, getSchedule } from '@/api/plans'
import {
  WEEKDAYS,
  dateRange,
  dayFormatter,
  formatDuration,
  formatTime,
  localDate,
  longDayFormatter,
  shiftDate,
  startOfWeek,
} from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import {
  PLAN_COLORS,
  planFocusLabel,
  planFromResponse,
  planTimeLabel,
  scheduleDate,
  slotOnDate,
} from '@/lib/plans'
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import ScheduleEditor from './ScheduleEditor.vue'

defineProps(PANEL_PROPS)

const MIN_TITLE_MINUTES = 22

const training = useTrainingStore()
const journal = useJournalStore()
const yard = useYardStore()

const weekTable = ref(null)
const table = ref(null)
const dailyList = ref(null)
const editor = ref(null)
const editorDialog = ref(null)
const editorDayLabel = computed(() =>
  editor.value ? longDayFormatter.format(localDate(editor.value.date)) + ' 일정' : '',
)
const status = ref('')
const skippedDates = ref([])
const plans = ref([])
const unplanned = ref([])
const loading = ref(false)
const error = ref('')
const now = ref(Date.now())
let request
let timer
let initialScroll = false
let active = true

const selected = computed(() => yard.schedule.selectedDate)
const dates = computed(() => dateRange(startOfWeek(selected.value), 7))
const rangeLabel = computed(
  () =>
    dayFormatter.format(localDate(dates.value[0])) +
    ' ~ ' +
    dayFormatter.format(localDate(dates.value.at(-1))),
)
const dayLabel = computed(() => longDayFormatter.format(localDate(selected.value)))
const today = computed(() => scheduleDate(now.value))
const localUnplanned = computed(() =>
  journal.records.flatMap((record, index) => {
    const endedAt = record.events?.at(-1)?.time
    if (record.planId || !Number.isFinite(endedAt) || endedAt <= record.startedAt) return []
    return [
      {
        id: `local-${index}`,
        name: record.name,
        startsAt: new Date(record.startedAt).toISOString(),
        endsAt: new Date(endedAt).toISOString(),
        focusSeconds: record.duration / 1000,
        unplanned: true,
      },
    ]
  }),
)
const blocks = computed(() => [...plans.value, ...unplanned.value, ...localUnplanned.value])

const columns = computed(() =>
  dates.value.map((day) =>
    blocks.value
      .map((item) => {
        const slot = slotOnDate(item.startsAt, item.endsAt, day)
        return slot ? { item, ...slot } : null
      })
      .filter(Boolean)
      .sort((left, right) => left.start - right.start),
  ),
)

const hours = computed(() =>
  Array.from({ length: 24 }, (_, hour) => {
    const start = hour * 60
    const end = start + 60
    return {
      label: formatTime(start),
      cells: dates.value.map((day, index) => {
        const booked = columns.value[index].filter(
          (entry) => entry.start < end && entry.end > start,
        )
        return {
          day,
          booked: booked.map((entry) => {
            const offset = Math.max(start, entry.start) - start
            const duration = Math.min(end, entry.end) - start - offset
            // 첫 시간 칸이 짧으면 제목을 그다음 칸에 표시합니다.
            const showTitle =
              duration >= MIN_TITLE_MINUTES && start - entry.start < MIN_TITLE_MINUTES
            const sharesTime = booked.some(
              (other) =>
                Boolean(entry.item.unplanned) !== Boolean(other.item.unplanned) &&
                entry.start < other.end &&
                entry.end > other.start,
            )
            return { ...entry, offset, duration, sharesTime, showTitle }
          }),
        }
      }),
    }
  }),
)

const entries = computed(() => columns.value[dates.value.indexOf(selected.value)])

async function refresh(clear = false) {
  request?.abort()
  const controller = new AbortController()
  request = controller
  if (clear) {
    plans.value = []
    unplanned.value = []
  }
  loading.value = true
  error.value = ''
  try {
    const data = await getSchedule(dates.value[0], dates.value.at(-1), controller.signal)
    if (controller.signal.aborted) return
    plans.value = data.plans.map(({ plan, ...info }) => ({ ...planFromResponse(plan), ...info }))
    unplanned.value = data.unplannedSessions.map((session) => ({
      ...session,
      name: session.title,
      startsAt: session.startedAt,
      endsAt: session.endedAt,
      unplanned: true,
    }))
    if (!initialScroll) {
      await nextTick()
      if (!controller.signal.aborted) setInitialScroll()
    }
  } catch (cause) {
    if (!controller.signal.aborted) error.value = errorMessage(cause, '일정을 불러오지 못했어요.')
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}

// 주간 데이터가 그려진 뒤 이른 일정이나 오전 9시에서 시작합니다.
function setInitialScroll() {
  const grid = table.value
  if (initialScroll || !grid || !weekTable.value) return
  const firstPlanRow = grid.querySelector('.side-week-plan')?.closest('tr')
  const morningRow = grid.tBodies[0].rows[9]
  const firstRow =
    firstPlanRow && firstPlanRow.rowIndex < morningRow.rowIndex ? firstPlanRow : morningRow
  weekTable.value.scrollTop = firstRow.offsetTop - grid.tHead.offsetHeight
  initialScroll = true
}

watch(
  () => dates.value[0],
  () => refresh(true),
  { immediate: true },
)

function planState(plan) {
  if (plan.active || training.session?.planId === plan.id) return '수련 중'
  if (now.value >= Date.parse(plan.endsAt)) return '지난 일정'
  return now.value >= Date.parse(plan.startsAt) ? '현재 일정' : '예정'
}

function blockStyle(entry) {
  const color = PLAN_COLORS[entry.item.colorKey]
  return {
    '--schedule-offset': `${(entry.offset / 60) * 100}%`,
    '--schedule-length': `${(entry.duration / 60) * 100}%`,
    '--schedule-background': color?.background,
  }
}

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
  if (editorDialog.value?.open) editorDialog.value.close()
  status.value = message
  skippedDates.value = []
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
  now.value = Date.now()
  yard.schedule.selectedDate = today.value
  closeEditor()
}

function openEditor(plan, date, time) {
  status.value = ''
  skippedDates.value = []
  editor.value = { plan, date: plan?.date ?? date, time: time ?? '', id: Date.now() }
  if (!editorDialog.value?.open) editorDialog.value?.showModal()
}

function onEditorClick(event) {
  if (event.target !== editorDialog.value) return
  const bounds = editorDialog.value.getBoundingClientRect()
  const outside =
    event.clientX < bounds.left ||
    event.clientX > bounds.right ||
    event.clientY < bounds.top ||
    event.clientY > bounds.bottom
  if (outside) onCancel()
}

async function onSaved(result) {
  const week = dates.value[0]
  yard.schedule.selectedDate = result.date ?? selected.value
  closeEditor('계획을 저장했어요.')
  skippedDates.value = result.skippedDates ?? []
  if (week === dates.value[0]) await refresh()
  focusSelectedDay()
}

async function removePlan(target) {
  const removedIds = new Set(await deletePlan(target))
  if (!active) return

  const deletingSeries = Boolean(target.afterPlanId)
  const inDeletedSeries = (plan) => deletingSeries && plan?.seriesId === target.id
  plans.value = plans.value
    .filter((plan) => !removedIds.has(plan.id))
    .map((plan) => (inDeletedSeries(plan) ? { ...plan, seriesStopped: true } : plan))
  const editing = editor.value?.plan
  if (removedIds.has(editing?.id) || inDeletedSeries(editing)) {
    closeEditor(deletingSeries ? '이후 반복 일정을 삭제했어요.' : '계획을 삭제했어요.')
    void focusSelectedDay()
  }
  void refresh()
}

function onCancel() {
  closeEditor()
  focusSelectedDay()
}

onMounted(() => {
  timer = setInterval(() => (now.value = Date.now()), 1000)
})
onBeforeUnmount(() => {
  active = false
  request?.abort()
  clearInterval(timer)
})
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
    <div class="schedule-shortcuts">
      <button type="button" class="quiet-button" @click="weekTable.focus()">주간표 보기</button>
      <button
        type="button"
        class="primary"
        :disabled="loading || Boolean(error)"
        @click="openEditor(null, selected)"
      >
        + 계획 추가
      </button>
    </div>
    <div class="journal-week-layout">
      <div
        ref="weekTable"
        class="journal-week-table"
        tabindex="0"
        role="region"
        aria-label="주간 계획표"
        :aria-busy="loading"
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
            <tr v-for="hour in hours" :key="hour.label">
              <th class="side-week-hour" scope="row">{{ hour.label }}</th>
              <td
                v-for="cell in hour.cells"
                :key="cell.day"
                :class="{ 'side-week-selected': cell.day === selected }"
              >
                <button
                  v-for="entry in cell.booked"
                  :key="entry.item.id"
                  class="side-week-plan"
                  :class="{
                    'side-week-shared': entry.sharesTime,
                    'side-week-unplanned': entry.item.unplanned,
                  }"
                  :style="blockStyle(entry)"
                  type="button"
                  :data-journal-date="cell.day"
                  :data-journal-plan="entry.item.unplanned ? null : entry.item.id"
                  :title="`${entry.item.name} (${planTimeLabel(entry.item.startsAt, entry.item.endsAt)})`"
                  :aria-label="`${entry.item.name} (${planTimeLabel(entry.item.startsAt, entry.item.endsAt)})`"
                  @click="selectDate(cell.day, entry.item.unplanned ? undefined : entry.item.id)"
                >
                  <template v-if="entry.showTitle">
                    <span>{{ entry.item.name }}</span>
                    <small v-if="entry.duration >= 42">{{ formatTime(entry.start) }}</small>
                  </template>
                </button>
                <button
                  v-if="!cell.booked.length"
                  class="side-week-add"
                  type="button"
                  :data-schedule-add="cell.day"
                  :data-time="hour.label"
                  :aria-label="addLabel(cell.day, hour.label)"
                  :disabled="loading || Boolean(error)"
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
        <div id="journal-schedule-list" ref="dailyList">
          <p v-if="loading && !entries.length" class="journal-empty" role="status">
            일정을 불러오는 중이에요.
          </p>
          <div v-if="error">
            <p class="hint" role="alert">{{ error }}</p>
            <button class="side-text-button" type="button" @click="refresh()">다시 불러오기</button>
          </div>
          <ul v-if="entries.length" class="plan-task-list">
            <li v-for="{ item } in entries" :key="item.id">
              <div v-if="item.unplanned" class="plan-task schedule-record">
                <time :datetime="item.startsAt">{{
                  planTimeLabel(item.startsAt, item.endsAt)
                }}</time>
                <strong>{{ item.name }}</strong>
                <span>{{ formatDuration(item.focusSeconds * 1000) }}</span>
                <small>{{
                  item.deletedPlanTitle
                    ? `삭제된 계획 · ${item.deletedPlanTitle}`
                    : '계획 없이 한 수련'
                }}</small>
              </div>
              <button
                v-else
                class="plan-task"
                type="button"
                :data-schedule-edit="item.id"
                @click="openEditor(item)"
              >
                <time :datetime="item.startsAt">{{
                  planTimeLabel(item.startsAt, item.endsAt)
                }}</time>
                <strong>{{ item.name }}</strong>
                <span>{{ planFocusLabel(item, journal.planFocusDuration(item.id)) }}</span>
                <small>{{ [item.subject, item.examName].filter(Boolean).join(' / ') }}</small>
                <span class="side-plan-state">{{ planState(item) }}</span>
                <small v-if="item.pushed">수련 때문에 밀렸어요</small>
              </button>
            </li>
          </ul>
          <p v-else-if="!loading && !error" class="journal-empty">잡힌 일정이 없어요.</p>
        </div>
        <dialog
          ref="editorDialog"
          class="panel journal-editor schedule-editor-dialog"
          aria-labelledby="schedule-editor-title"
          @cancel.prevent="onCancel"
          @click="onEditorClick"
        >
          <div class="panel-fabric" aria-hidden="true"></div>
          <header class="panel-heading">
            <h2 id="schedule-editor-title">{{ editorDayLabel }}</h2>
            <button class="close-button" type="button" aria-label="계획 창 닫기" @click="onCancel">
              ×
            </button>
          </header>
          <div class="panel-content">
            <ScheduleEditor
              v-if="editor"
              :key="editor.id"
              :plan="editor.plan"
              :date="editor.date"
              :time="editor.time"
              :week-plans="plans"
              :remove-plan="removePlan"
              @cancel="onCancel"
              @saved="onSaved"
            />
          </div>
        </dialog>
        <p class="hint journal-schedule-status" role="status">{{ status }}</p>
        <details v-if="skippedDates.length" class="hint">
          <summary>겹쳐서 건너뛴 날짜 {{ skippedDates.length }}개</summary>
          <p>{{ skippedDates.join(', ') }}</p>
        </details>
      </section>
    </div>
  </section>
</template>

<style scoped>
.side-data .side-week-plan {
  background: var(--schedule-background, #e5e8d1);
}

.side-week-plan.side-week-unplanned {
  --schedule-background: #eee4d8;
}

.schedule-record {
  padding: 5px 2px;
  border-bottom: 1px solid var(--line);
}
</style>
