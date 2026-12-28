<script setup>
// 수련록: 월간 달력에서 일정과 시험이 많은 날일수록 날짜 아래 원을 진하게 표시하고,
// 날짜를 누르면 달력을 위로 올리고 그날 일정과 수련 기록을 아래에 펼친다.
import { computed, onMounted, ref } from 'vue'
import { getEvents } from '@/api/events'
import { getRecords } from '@/api/records'
import { useApiQuery } from '@/composables/useApiQuery'
import {
  daysBetween,
  formatDuration,
  localDate,
  longDayFormatter,
  monthFormatter,
  shiftMonth,
} from '@/lib/dates'
import {
  CALENDAR_WEEKDAYS,
  EVENT_COLORS,
  dayTimes,
  entriesOn,
  monthWeeks,
  repeatLabel,
  shiftTime,
} from '@/lib/events'
import { PANEL_PROPS } from '@/lib/panel'
import { trainingRecord } from '@/lib/records'
import { listTimelapses } from '@/lib/timelapse'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'
import EventEditor from './EventEditor.vue'
import RecordSession from './RecordSession.vue'

const DOT_LEVELS = 4
const SWIPE_DISTANCE = 60

defineProps(PANEL_PROPS)
const exams = useExamStore()
const journal = useJournalStore()
const yard = useYardStore()

const editor = ref(null)
const status = ref('')
const videoIds = ref(new Set())
const view = computed(() => yard.recordView)
const today = computed(() => journal.focusToday())
// 수련 상세에서 돌아와 펼쳐 둔 회차를 다시 보여 줄 때만 그 회차로 초점을 옮긴다.
const restoring = ref(view.value.expanded !== undefined)

// ------------------------------------------------------------
// 1. 월간 달력
// ------------------------------------------------------------

const weeks = computed(() => monthWeeks(view.value.date))
const month = computed(() => view.value.date.slice(0, 7))
const eventsQuery = useApiQuery(
  () => weeks.value[0][0] + '/' + weeks.value.at(-1)[6],
  (range, signal) => getEvents(...range.split('/'), signal),
  '일정을 불러오지 못했어요.',
)
const entries = computed(() => [
  ...exams.items.map((exam) => ({
    id: 'exam-' + exam.id,
    title: exam.name,
    startDate: exam.examDate,
    endDate: exam.examDate,
    exam: true,
  })),
  ...(eventsQuery.data.value ?? []),
])
const calendar = computed(() =>
  weeks.value.map((week) =>
    week.map((day, index) => {
      const count = entriesOn(entries.value, day).length
      return {
        day,
        number: Number(day.slice(8)),
        sunday: index === 0,
        saturday: index === 6,
        outside: !day.startsWith(month.value),
        level: Math.min(count, DOT_LEVELS),
        label: longDayFormatter.format(localDate(day)) + (count ? `, 일정 ${count}개` : ''),
      }
    }),
  ),
)

function accent(entry) {
  return entry.exam ? null : { '--event-accent': EVENT_COLORS[entry.colorKey].accent }
}

/** 1. 달을 옮기면 날짜 목록을 닫고 그 달 1일 선택 (이번 달이면 오늘) */
function showMonth(day) {
  const first = shiftMonth(day)
  const current = first === shiftMonth(today.value)
  Object.assign(view.value, {
    date: current ? today.value : first,
    open: false,
    expanded: undefined,
  })
  status.value = ''
}

function stepMonth(step) {
  showMonth(shiftMonth(view.value.date, step))
}

let touch = null
function onTouchStart(event) {
  const [point] = event.touches
  touch = event.touches.length === 1 ? { x: point.clientX, y: point.clientY } : null
}

/** 1. 가로로 충분히 민 경우에만 이전 달 또는 다음 달로 이동 */
function onTouchEnd(event) {
  if (!touch) return
  const [point] = event.changedTouches
  const x = point.clientX - touch.x
  const y = point.clientY - touch.y
  touch = null
  if (Math.abs(x) > SWIPE_DISTANCE && Math.abs(x) > Math.abs(y) * 2) stepMonth(x < 0 ? 1 : -1)
}

onMounted(async () => {
  void exams.refresh()
  try {
    videoIds.value = new Set((await listTimelapses()).map(({ id }) => id))
  } catch {
    videoIds.value = new Set()
  }
})

// ------------------------------------------------------------
// 2. 고른 날짜의 일정과 수련 기록
// ------------------------------------------------------------

const dayLabel = computed(
  () => view.value.date.slice(0, 4) + '년 ' + longDayFormatter.format(localDate(view.value.date)),
)
const dayEntries = computed(() =>
  entriesOn(entries.value, view.value.date)
    .map((entry) => ({ entry, times: dayTimes(entry, view.value.date) }))
    .sort((a, b) => order(a).localeCompare(order(b))),
)
const recordsQuery = useApiQuery(
  () => (view.value.open && view.value.date <= today.value ? view.value.date : null),
  async (date, signal) => ({ date, records: date ? await getRecords(date, signal) : [] }),
  '수련 기록을 불러오지 못했어요.',
)
const records = computed(() =>
  recordsQuery.data.value?.date === view.value.date
    ? recordsQuery.data.value.records.map(trainingRecord)
    : [],
)
const focusTotal = computed(() =>
  formatDuration(records.value.reduce((sum, { duration }) => sum + duration, 0)),
)

function order({ entry, times }) {
  return entry.exam ? '0' : times.length === 1 ? '1' : '2' + times[0]
}

function countdown(day) {
  const days = daysBetween(today.value, day)
  if (days < 0) return '지난 시험'
  return days ? `시험 D-${days}` : '시험 D-Day'
}

/** 1. 고른 날짜를 다시 누르면 목록 닫기, 다른 날짜면 그날 목록 열기 */
function selectDay(day) {
  const open = !(view.value.open && view.value.date === day)
  Object.assign(view.value, { date: day, open, expanded: undefined, scrollTop: undefined })
  restoring.value = false
  status.value = ''
}

function toggleSession(id) {
  view.value.expanded = view.value.expanded === id ? undefined : id
  restoring.value = false
}

// ------------------------------------------------------------
// 3. 일정 추가와 수정
// ------------------------------------------------------------

/**
 * 새 일정 열기
 * 1. 오늘이면 다음 정시, 다른 날이면 오전 9시를 시작 시각으로 사용
 * 2. 밤 11시 이후라 다음 날로 넘어가면 다음 날 0시로 시작
 */
function addEvent() {
  const date = view.value.date
  const start =
    date === today.value
      ? shiftTime({ date, time: String(new Date().getHours()).padStart(2, '0') + ':00' }, 60)
      : { date, time: '09:00' }
  editor.value.open(null, start)
}

/** 1. 저장한 날짜로 옮겨 목록을 열고 일정 다시 조회, 삭제했으면 보던 날짜 유지 */
function onChanged({ date, message }) {
  Object.assign(view.value, { date: date ?? view.value.date, open: true })
  status.value = message
  eventsQuery.refresh()
}

function onStale(message) {
  status.value = message
  view.value.open = true
  eventsQuery.refresh()
}
</script>

<template>
  <section
    class="calendar"
    :class="{ 'calendar-split': view.open }"
    :style="{ '--calendar-weeks': weeks.length }"
  >
    <div class="calendar-body">
      <header class="calendar-heading">
        <button type="button" aria-label="이전 달" @click="stepMonth(-1)">‹</button>
        <h3 aria-live="polite">{{ monthFormatter.format(localDate(view.date)) }}</h3>
        <button type="button" aria-label="다음 달" @click="stepMonth(1)">›</button>
        <button class="calendar-today" type="button" @click="showMonth(today)">오늘</button>
      </header>
      <div class="calendar-weekdays" aria-hidden="true">
        <span v-for="weekday in CALENDAR_WEEKDAYS" :key="weekday">{{ weekday }}</span>
      </div>
      <p v-if="eventsQuery.error.value" class="hint calendar-error" role="alert">
        {{ eventsQuery.error.value }}
        <button class="side-text-button" type="button" @click="eventsQuery.refresh()">
          다시 불러오기
        </button>
      </p>
      <div
        class="calendar-weeks"
        :aria-busy="eventsQuery.loading.value"
        @touchstart.passive="onTouchStart"
        @touchend.passive="onTouchEnd"
      >
        <div v-for="week in calendar" :key="week[0].day" class="calendar-week">
          <button
            v-for="cell in week"
            :key="cell.day"
            class="calendar-day"
            :class="{
              'calendar-outside': cell.outside,
              'calendar-sunday': cell.sunday,
              'calendar-saturday': cell.saturday,
            }"
            type="button"
            :data-day="cell.day"
            :aria-label="cell.label"
            :aria-pressed="String(view.open && cell.day === view.date)"
            :aria-current="cell.day === today ? 'date' : null"
            @click="selectDay(cell.day)"
          >
            <span>{{ cell.number }}</span>
            <i v-if="cell.level" class="calendar-dot" :data-level="cell.level"></i>
          </button>
        </div>
      </div>
    </div>

    <Transition name="calendar-sheet">
      <section v-if="view.open" class="calendar-sheet" aria-labelledby="calendar-day-title">
        <header>
          <h3 id="calendar-day-title">{{ dayLabel }}</h3>
          <button type="button" aria-label="날짜 목록 닫기" @click="view.open = false">
            <svg viewBox="0 0 18 18" aria-hidden="true"><path d="M2 2 16 16M16 2 2 16" /></svg>
          </button>
        </header>
        <div class="calendar-sheet-body">
          <p v-if="status" class="hint calendar-status" role="status">{{ status }}</p>
          <ul class="calendar-list">
            <li v-for="{ entry, times } in dayEntries" :key="entry.id">
              <component
                :is="entry.exam ? 'div' : 'button'"
                class="calendar-entry"
                :class="{ 'calendar-exam': entry.exam }"
                :type="entry.exam ? null : 'button'"
                :style="accent(entry)"
                @click="entry.exam || editor.open(entry)"
              >
                <span class="calendar-times">
                  <template v-if="entry.exam">시험</template>
                  <time v-for="time in entry.exam ? [] : times" v-else :key="time">{{ time }}</time>
                </span>
                <span class="calendar-mark" aria-hidden="true"></span>
                <span class="calendar-title">
                  <strong>{{ entry.title }}</strong>
                  <small v-if="entry.exam">{{ countdown(entry.startDate) }}</small>
                  <small v-else-if="entry.repeat">{{ repeatLabel(entry.repeat) }}</small>
                </span>
              </component>
            </li>
          </ul>
          <p v-if="!dayEntries.length" class="journal-empty">
            {{ eventsQuery.loading.value ? '일정을 불러오는 중이에요.' : '일정이 없어요.' }}
          </p>
          <section v-if="view.date <= today" class="calendar-training">
            <header>
              <h4>수련 기록</h4>
              <span v-if="records.length">순공 {{ focusTotal }}</span>
            </header>
            <ul v-if="records.length" class="record-lines">
              <li v-for="record in records" :key="record.sessionId" class="record-line">
                <RecordSession
                  :record="record"
                  :index="record.sessionId"
                  :has-device-video="videoIds.has(record.sessionId)"
                  :open="record.sessionId === view.expanded"
                  :restoring="restoring"
                  origin="records"
                  @toggle="toggleSession"
                />
              </li>
            </ul>
            <div v-else-if="recordsQuery.error.value" class="journal-empty" role="alert">
              {{ recordsQuery.error.value }}
              <button class="side-text-button" type="button" @click="recordsQuery.refresh()">
                다시 시도
              </button>
            </div>
            <p
              v-else-if="recordsQuery.loading.value"
              class="journal-empty calendar-loading"
              role="status"
            >
              수련 기록을 불러오는 중이에요.
            </p>
            <p v-else class="journal-empty">이날 남긴 수련 기록이 없어요.</p>
          </section>
        </div>
      </section>
    </Transition>
    <button class="calendar-add" type="button" aria-label="일정 추가" @click="addEvent">
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 4v16M4 12h16" /></svg>
    </button>
    <EventEditor ref="editor" @changed="onChanged" @stale="onStale" />
  </section>
</template>

<style scoped>
/* 움직이는 동안 칸 크기를 다시 계산하지 않도록 달력과 날짜 목록의 위치만 옮긴다. */
.calendar {
  --calendar-head: 52px;
  --calendar-names: 26px;
  --calendar-row: clamp(44px, 8cqh, 58px);
  position: relative;
  min-height: 0;
  height: 100%;
  overflow: hidden;
  container-type: size;
}
.calendar-body {
  display: flex;
  position: absolute;
  inset: 0 0 auto;
  flex-direction: column;
  max-height: 100cqh;
  transform: translateY(max(0px, 50cqh - 50%));
}
.calendar-split .calendar-body {
  transform: none;
}
@media (prefers-reduced-motion: no-preference) {
  .calendar-body,
  .calendar-sheet-enter-active,
  .calendar-sheet-leave-active {
    transition: transform 0.34s cubic-bezier(0.25, 0.8, 0.3, 1);
  }
  .calendar-sheet-enter-from,
  .calendar-sheet-leave-to {
    transform: translateY(calc(100% + 20px));
  }
  .calendar-training .record-lines {
    animation: calendar-appear 0.2s ease-out;
  }
}
@keyframes calendar-appear {
  from {
    opacity: 0;
  }
}
.calendar button {
  border: 0;
  color: inherit;
  background: none;
}
.calendar-heading {
  display: flex;
  flex: none;
  align-items: center;
  gap: 2px;
  height: var(--calendar-head);
  padding: 6px 8px 2px;
}
.calendar-heading h3 {
  margin: 0;
  font: 700 20px/1.3 var(--serif);
}
.calendar-heading button {
  min-width: 44px;
  min-height: 44px;
  font-size: 22px;
}
.calendar-heading .calendar-today {
  margin-left: auto;
  color: var(--gold);
  font-size: 15px;
}
.calendar-weekdays {
  display: grid;
  flex: none;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  height: var(--calendar-names);
  color: var(--soft);
  font-size: 13px;
  text-align: center;
}
.calendar-weekdays span:first-child,
.calendar .calendar-sunday {
  color: #a8382b;
}
.calendar-weekdays span:last-child,
.calendar .calendar-saturday {
  color: #2f6286;
}
.calendar-error {
  position: absolute;
  inset: var(--calendar-head) 0 auto;
  z-index: 1;
  margin: 0;
  padding: 4px 12px;
  background: #fff6e3;
}
.calendar-weeks {
  flex: 0 1 calc(var(--calendar-row) * 6);
  min-height: 0;
  overflow: hidden auto;
  overscroll-behavior: contain;
}
.calendar-week {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  height: var(--calendar-row);
}
.calendar .calendar-day {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  min-width: 0;
  padding: 0 0 12px;
  position: relative;
  font-size: 17px;
  font-variant-numeric: tabular-nums;
}
.calendar-day span {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 9px;
}
.calendar .calendar-outside {
  opacity: 0.38;
}
.calendar-day[aria-current='date'] span {
  border-radius: 50%;
  background: var(--cinnabar);
  color: #fff6e4;
  font-weight: 700;
}
.calendar-day[aria-pressed='true'] span {
  border-radius: 9px;
  background: #2f6286;
  color: #fff6e4;
  font-weight: 700;
}
.calendar-dot {
  position: absolute;
  top: calc(50% + 13px);
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--dot);
}
.calendar-dot[data-level='1'] {
  --dot: #a5c3d6;
}
.calendar-dot[data-level='2'] {
  --dot: #6a9dbd;
}
.calendar-dot[data-level='3'] {
  --dot: #2f6f97;
}
.calendar-dot[data-level='4'] {
  --dot: #0f3a57;
}
.calendar-sheet {
  display: flex;
  position: absolute;
  inset: min(
      var(--calendar-head) + var(--calendar-names) + var(--calendar-row) * var(--calendar-weeks) +
        6px,
      72cqh
    )
    0 0;
  flex-direction: column;
  border-top: 1px solid #c59a5f;
  border-radius: 14px 14px 0 0;
  background: #fff9ed;
  box-shadow: 0 -4px 14px #5c3b1a2e;
}
.calendar-sheet > header {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: space-between;
  padding: 0 4px 0 16px;
  border-bottom: 1px solid var(--line);
}
.calendar-sheet h3 {
  margin: 0;
  font: 400 17px/1.3 var(--serif);
}
.calendar-sheet > header button {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
}
.calendar svg {
  width: 15px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2;
  stroke-linecap: round;
}
.calendar-sheet-body {
  flex: 1;
  min-height: 0;
  padding-bottom: calc(84px + var(--safe-bottom));
  overflow: hidden auto;
  overscroll-behavior: contain;
}
.calendar-status {
  margin: 0;
  padding: 8px 16px 0;
}
.calendar-list {
  margin: 0;
  padding: 0;
  list-style: none;
}
.calendar .calendar-entry {
  display: grid;
  grid-template-columns: 52px 4px minmax(0, 1fr);
  gap: 12px;
  width: 100%;
  min-height: 58px;
  padding: 0 16px 0 12px;
  border-bottom: 1.5px solid var(--line);
  text-align: left;
}
.calendar-times {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: space-evenly;
  color: var(--soft);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}
.calendar-mark {
  background: color-mix(in srgb, var(--event-accent) 72%, #fff6e3);
}
.calendar-exam .calendar-mark {
  background: var(--cinnabar);
}
.calendar-title {
  display: grid;
  align-content: center;
  overflow-wrap: anywhere;
}
.calendar-title strong {
  font-size: 16px;
}
.calendar-title small {
  color: var(--soft);
  font-size: 12.5px;
}
.calendar .journal-empty {
  margin: 0;
  padding: 14px 16px;
}
/* 기록이 바로 오면 불러오는 문구를 보이지 않게 한다. */
.calendar-loading {
  animation: calendar-appear 0.2s 0.4s ease-out backwards;
}
.calendar-training > header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 14px 16px 6px;
}
.calendar-training h4 {
  margin: 0;
  font-size: 15px;
}
.calendar-training header span {
  color: var(--soft);
  font-size: 13px;
}
.calendar-training .record-lines {
  padding-inline: 12px;
}
.calendar .calendar-add {
  position: absolute;
  right: 18px;
  bottom: calc(18px + var(--safe-bottom));
  display: grid;
  place-items: center;
  width: 54px;
  height: 54px;
  border: 1px solid #792f21;
  border-radius: 50%;
  background: var(--cinnabar);
  color: #fff6e4;
  box-shadow: 0 4px 12px #3b1c1059;
}
.calendar .calendar-add svg {
  width: 24px;
}
</style>
