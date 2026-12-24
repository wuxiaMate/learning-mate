<script setup>
import { computed, nextTick, ref, useTemplateRef } from 'vue'
import { errorMessage } from '@/api/errors'
import { WEEKDAYS, formatDuration, localDate, longDayFormatter } from '@/lib/dates'
import { PLAN_COLORS, planTimeLabel } from '@/lib/plans'
import { materialKey } from '@/lib/studyMaterial'
import CurriculumItemEditor from './CurriculumItemEditor.vue'
import StudyPlanGuide from './StudyPlanGuide.vue'

const props = defineProps({ draft: { type: Object, required: true } })

// 공부하지 않는 시간대를 접은 줄의 높이 (한 시간 줄 = 1)
const GAP = 0.4

const selectedDate = ref('')
const openSlot = ref('')
const editing = ref(false)
const problem = ref('')
const dayList = useTemplateRef('dayList')

const plans = computed(() => props.draft.plans)
const lectureCount = computed(() => plans.value.filter((plan) => plan.lecture).length)
const totalMinutes = computed(() => plans.value.reduce((sum, plan) => sum + plan.minutes, 0))
const day = computed(() => selectedDate.value || plans.value[0]?.date || props.draft.dates[0])
const dayPlans = computed(() => plans.value.filter((plan) => plan.date === day.value))
const dayExisting = computed(() =>
  props.draft.piecesOn(props.draft.existing, day.value).map(({ plan }) => plan),
)
const weekday = (date) => WEEKDAYS[(localDate(date).getDay() + 6) % 7]
const material = (plan) => materialKey({ ...props.draft.state, unitKey: plan.unitKey })
const longDay = (date) => longDayFormatter.format(localDate(date))

/** 계획이 있는 시간만 한 줄씩 두고 사이의 빈 시간은 얇은 줄 하나로 접음 */
const rows = computed(() => {
  const used = new Set()
  for (const date of props.draft.dates) {
    for (const { start, end } of props.draft.piecesOn(plans.value, date)) {
      for (let hour = Math.floor(start / 60); hour * 60 < end; hour++) used.add(hour)
    }
  }
  const result = []
  let top = 0
  for (const hour of [...used].sort((left, right) => left - right)) {
    const last = result.at(-1)
    if (last && last.to < hour * 60) {
      result.push({ from: last.to, to: hour * 60, top, size: GAP, gap: true })
      top += GAP
    }
    result.push({ from: hour * 60, to: hour * 60 + 60, top, size: 1 })
    top += 1
  }
  return result
})
const height = computed(() => rows.value.reduce((sum, row) => sum + row.size, 0))

function offset(minute) {
  const row = rows.value.find(({ to }) => minute <= to)
  if (!row) return height.value
  return row.top + (Math.max(0, minute - row.from) / (row.to - row.from)) * row.size
}

function place({ start, end }) {
  const top = offset(start)
  return { '--top': top, '--size': offset(end) - top }
}

function paint(plan) {
  const { accent, background } = PLAN_COLORS[plan.subjectInfo.color]
  return { '--accent': accent, '--fill': background }
}

const columns = computed(() =>
  props.draft.dates.map((date) => ({
    date,
    existing: props.draft
      .piecesOn(props.draft.existing, date)
      .map((piece) => ({ ...piece, style: place(piece) }))
      .filter((piece) => piece.style['--size'] > 0),
    plans: props.draft.piecesOn(plans.value, date).map((piece) => ({
      ...piece,
      style: { ...place(piece), ...paint(piece.plan) },
    })),
  })),
)

function planLabel(plan) {
  return [
    `${longDay(plan.date)} ${plan.time}`,
    plan.subjectInfo.name,
    `${plan.minutes}분`,
    plan.conflicts.length && '다른 일정과 겹침',
    plan.edited && '수정함',
  ]
    .filter(Boolean)
    .join(', ')
}

function dayLabel(date) {
  const count = plans.value.filter((plan) => plan.date === date).length
  return `${longDay(date)}, 계획 ${count}개`
}

function selectDay(date) {
  selectedDate.value = date
  openSlot.value = ''
  editing.value = false
}

async function selectPlan(plan) {
  selectedDate.value = plan.date
  openSlot.value = plan.slotId
  editing.value = false
  await nextTick()
  dayList.value?.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
}

function toggle(plan) {
  openSlot.value = openSlot.value === plan.slotId ? '' : plan.slotId
  editing.value = false
}

/** 1. 빼기·되돌리기 실행, 실패하면 이전 상태를 두고 안내 */
async function run(action) {
  problem.value = ''
  try {
    await action()
  } catch (cause) {
    problem.value = errorMessage(cause, '반영하지 못했어요. 다시 시도해 주세요.')
  }
}

function applied(date) {
  selectedDate.value = date
  editing.value = false
}

const removedTitle = computed(() => {
  const removed = props.draft.state.removed
  if (!removed) return ''
  return (
    removed.title ??
    props.draft.state.original.find((item) => item.slotId === removed.slotId)?.title
  )
})

defineExpose({ selectPlan, editing })
</script>

<template>
  <section class="curriculum-preview" aria-label="7일 일정표">
    <div class="curriculum-summary">
      <p>
        공부 {{ plans.length }}회 · {{ formatDuration(totalMinutes * 60000) }}
        <template v-if="lectureCount"> · 강의 {{ lectureCount }}회</template>
      </p>
      <button
        v-if="draft.edited"
        class="side-text-button"
        type="button"
        :disabled="draft.busy"
        @click="draft.resetAll()"
      >
        전체 되돌리기
      </button>
    </div>

    <div
      v-if="plans.length"
      class="curriculum-board"
      role="group"
      aria-label="날짜별 계획"
      :style="{ '--days': draft.dates.length }"
    >
      <div class="curriculum-board-head">
        <span aria-hidden="true"></span>
        <button
          v-for="date in draft.dates"
          :key="date"
          type="button"
          class="curriculum-day"
          :data-curriculum-date="date"
          :aria-label="dayLabel(date)"
          :aria-pressed="String(date === day)"
          @click="selectDay(date)"
        >
          <span>{{ weekday(date) }}</span>
          <b>{{ Number(date.slice(8)) }}</b>
        </button>
      </div>
      <div
        class="curriculum-board-body"
        :class="{ 'curriculum-board-dense': height > 10 }"
        :style="{ '--rows': height }"
      >
        <ol class="curriculum-hours" aria-hidden="true">
          <li
            v-for="row in rows"
            :key="row.from"
            :class="{ gap: row.gap }"
            :style="{ '--top': row.top, '--size': row.size }"
          >
            {{ row.gap ? '⋮' : String(row.from / 60).padStart(2, '0') }}
          </li>
        </ol>
        <div
          v-for="column in columns"
          :key="column.date"
          class="curriculum-column"
          :class="{ selected: column.date === day }"
        >
          <span
            v-for="row in rows"
            :key="row.from"
            class="curriculum-line"
            :class="{ gap: row.gap }"
            :style="{ '--top': row.top, '--size': row.size }"
            aria-hidden="true"
          ></span>
          <span
            v-for="piece in column.existing"
            :key="piece.plan.id"
            class="curriculum-block existing"
            :style="piece.style"
            :title="piece.plan.name"
            aria-hidden="true"
          >
            {{ piece.plan.name }}
          </span>
          <button
            v-for="piece in column.plans"
            :key="piece.plan.slotId"
            type="button"
            class="curriculum-block"
            :class="{ conflict: piece.plan.conflicts.length, open: openSlot === piece.plan.slotId }"
            :style="piece.style"
            :data-curriculum-slot="piece.plan.slotId"
            :aria-label="planLabel(piece.plan)"
            @click="selectPlan(piece.plan)"
          >
            <span>{{ piece.plan.subjectInfo.short }}</span>
            <b v-if="piece.plan.conflicts.length">!</b>
          </button>
        </div>
      </div>
    </div>
    <p v-else class="hint">담을 계획이 없어요. 전체 되돌리기를 누르면 처음 제안으로 돌아가요.</p>

    <p v-if="draft.conflicted.length" class="curriculum-warning" role="status">
      <b>!</b> 다른 일정과 겹치는 계획 {{ draft.conflicted.length }}개. 시간을 바꾸거나 빼야 담을 수
      있어요.
    </p>
    <p v-if="draft.existingFailed" class="hint" role="status">
      기존 일정을 불러오지 못했어요. 겹치는 계획은 완료할 때 알려 드려요.
    </p>
    <p v-if="removedTitle" class="curriculum-removed" role="status">
      ‘{{ removedTitle }}’ 계획을 뺐어요.
      <button
        class="side-text-button"
        type="button"
        :disabled="draft.busy"
        @click="run(draft.undoRemove)"
      >
        되돌리기
      </button>
    </p>
    <p v-if="problem" class="hint" role="alert">{{ problem }}</p>

    <section v-if="plans.length" ref="dayList" class="curriculum-day-list">
      <h4>
        {{ longDay(day) }} · 계획 {{ dayPlans.length }}개
        <template v-if="dayExisting.length"> · 기존 일정 {{ dayExisting.length }}개</template>
      </h4>
      <p v-for="plan in dayExisting" :key="plan.id" class="curriculum-existing">
        {{ planTimeLabel(plan.startsAt, plan.endsAt) }} {{ plan.name }} (기존 일정)
      </p>
      <article
        v-for="plan in dayPlans"
        :key="plan.slotId"
        class="curriculum-card"
        :style="paint(plan)"
      >
        <button
          type="button"
          class="curriculum-card-head"
          :aria-expanded="String(openSlot === plan.slotId)"
          @click="toggle(plan)"
        >
          <span class="curriculum-card-time">{{ planTimeLabel(plan.startsAt, plan.endsAt) }}</span>
          <strong>{{ draft.tracked ? plan.subjectInfo.name : plan.title }}</strong>
          <span v-if="plan.conflicts.length" class="agent-tag">겹침</span>
          <span v-if="plan.edited" class="agent-tag">수정함</span>
          <span v-if="plan.focus" class="curriculum-card-focus">{{ plan.focus }}</span>
          <small v-if="plan.lecture">▶ 강의 {{ plan.blocks[0].minutes }}분</small>
        </button>
        <div v-if="openSlot === plan.slotId" class="curriculum-card-body">
          <p v-for="other in plan.conflicts" :key="other.id ?? other.slotId" class="hint">
            ‘{{ other.name }}’ ({{ planTimeLabel(other.startsAt, other.endsAt) }})과 겹쳐요.
          </p>
          <CurriculumItemEditor
            v-if="editing"
            :draft="draft"
            :plan="plan"
            @cancel="editing = false"
            @applied="applied"
          />
          <template v-else>
            <p v-if="draft.tracked" class="curriculum-card-title">
              {{ plan.title }}
              <small v-if="plan.reason">{{ plan.reason }}</small>
            </p>
            <StudyPlanGuide
              v-if="plan.blocks"
              :stage="draft.state.stage"
              :unit-key="material(plan)"
              :blocks="plan.blocks"
              :todo="plan.todo"
              :check="plan.check"
              :lecture="plan.lecture"
              :references="plan.references"
            />
            <p v-else-if="plan.detail" class="curriculum-card-detail">{{ plan.detail }}</p>
            <div class="schedule-actions">
              <button
                v-if="plan.edited"
                class="side-text-button"
                type="button"
                :disabled="draft.busy"
                @click="run(() => draft.reset(plan.slotId))"
              >
                처음 제안으로
              </button>
              <button
                class="quiet-button"
                type="button"
                :disabled="draft.busy"
                @click="run(() => draft.remove(plan.slotId))"
              >
                이 계획 빼기
              </button>
              <button
                class="quiet-button"
                type="button"
                :disabled="draft.busy"
                @click="editing = true"
              >
                수정
              </button>
            </div>
          </template>
        </div>
      </article>
      <p v-if="!dayPlans.length" class="hint">이 날은 공부 계획이 없어요.</p>
    </section>
  </section>
</template>

<style scoped>
.curriculum-preview {
  display: grid;
  gap: 8px;
  min-width: 0;
}
.curriculum-preview p {
  margin: 0;
}
.curriculum-summary,
.curriculum-removed {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 4px 12px;
}
.curriculum-board {
  --hours: 30px;
  border: 1px solid var(--line);
  border-radius: 6px;
  overflow: hidden;
  background: #fffaf0;
}
.curriculum-board-head,
.curriculum-board-body {
  display: grid;
  grid-template-columns: var(--hours) repeat(var(--days), minmax(0, 1fr));
}
.curriculum-board-head {
  border-bottom: 1px solid var(--line);
  background: #efe2c9;
}
.side-data button.curriculum-day {
  display: grid;
  justify-items: center;
  min-width: 0;
  min-height: 44px;
  padding: 4px 0;
  border: 0;
  border-inline-start: 1px solid var(--line);
  border-radius: 0;
  background: transparent;
  color: var(--paper);
  font: 12px/1.2 var(--sans);
}
.curriculum-day b {
  font-size: 15px;
}
.side-data button.curriculum-day[aria-pressed='true'] {
  background: #fff1e2;
  color: #872f25;
  box-shadow: inset 0 -3px #872f25;
}
.curriculum-board-body {
  --hour: 46px;
  height: calc(var(--rows) * var(--hour));
}
.curriculum-board-dense {
  --hour: 30px;
}
.curriculum-hours {
  position: relative;
  margin: 0;
  padding: 0;
  list-style: none;
  color: var(--soft);
  font-size: 11px;
  text-align: center;
  font-variant-numeric: tabular-nums;
}
.curriculum-hours li,
.curriculum-line,
.curriculum-block {
  position: absolute;
  inset-inline: 0;
  top: calc(var(--top) * var(--hour));
  height: calc(var(--size) * var(--hour));
}
.curriculum-hours li.gap {
  line-height: 1;
}
.curriculum-column {
  position: relative;
  min-width: 0;
  border-inline-start: 1px solid var(--line);
}
.curriculum-column.selected {
  background: #fff1e2;
}
.curriculum-line {
  border-bottom: 1px solid rgb(128 72 40 / 18%);
}
.curriculum-line.gap {
  background: rgb(128 72 40 / 8%);
}
.side-data button.curriculum-block,
.curriculum-block {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 2px;
  box-sizing: border-box;
  width: 100%;
  min-width: 0;
  min-height: 0;
  margin: 0;
  padding: 0 1px;
  overflow: hidden;
  border: 1px solid var(--accent);
  border-radius: 4px;
  background: var(--fill);
  color: #33241a;
  font: 700 13px/1.15 var(--sans);
  text-align: center;
}
.curriculum-block.existing {
  background: #c9c3ba;
  color: #4d463d;
  font-weight: 400;
  font-size: 11px;
  border-color: #9b948a;
}
.side-data button.curriculum-block.conflict {
  flex-direction: column;
  border: 2px solid #b3261e;
}
.curriculum-block b {
  display: grid;
  place-items: center;
  flex: none;
  width: 15px;
  height: 15px;
  border-radius: 50%;
  background: #b3261e;
  color: #fff;
  font-size: 11px;
}
.side-data button.curriculum-block.open {
  outline: 2px solid #39291c;
  outline-offset: -2px;
}
.side-data button.curriculum-block:focus-visible,
.side-data button.curriculum-day:focus-visible {
  outline: 3px solid #39291c;
  outline-offset: -3px;
}
.curriculum-warning,
.curriculum-removed {
  padding: 6px 10px;
  background: #fff3df;
  font-size: 14px;
}
.curriculum-day-list {
  display: grid;
  gap: 6px;
  scroll-margin-block: 8px 72px;
}
.curriculum-day-list h4 {
  margin: 4px 0 0;
}
.curriculum-existing {
  color: var(--soft);
  font-size: 13px;
}
.curriculum-card {
  min-width: 0;
  border: 1px solid var(--line);
  border-radius: 4px;
  background: #fffdf7;
}
.side-data button.curriculum-card-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 10px;
  width: 100%;
  min-height: 44px;
  padding: 8px 10px;
  border: 0;
  background: transparent;
  color: var(--paper);
  text-align: left;
}
.curriculum-card-time {
  color: var(--soft);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}
.curriculum-card-focus {
  flex: 1 0 100%;
}
.curriculum-card-head small {
  color: var(--soft);
}
.curriculum-card-body {
  display: grid;
  gap: 10px;
  padding: 8px 10px 10px;
  border-top: 1px solid var(--line);
}
.curriculum-card-title {
  font-weight: 700;
}
.curriculum-card-title small {
  display: block;
  color: var(--soft);
  font-weight: 400;
}
.curriculum-card-detail {
  white-space: pre-line;
}
</style>
