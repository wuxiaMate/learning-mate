<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { draftPeriod, overlaps } from '@/composables/useCurriculumDraft'
import { formatTime, timeMinutes, weekBounds } from '@/lib/dates'
import { PLAN_TITLE_MAX } from '@/lib/inputLimits'
import {
  nextFreeMinute,
  planMinutes,
  planTimeLabel,
  scheduleTimeValue,
  splitScheduleTime,
} from '@/lib/plans'
import ScheduleTimeField from './ScheduleTimeField.vue'

const TODO_MAX = 100

const props = defineProps({
  draft: { type: Object, required: true },
  plan: { type: Object, required: true },
})
const emit = defineEmits(['cancel', 'applied'])

const { plan, draft } = props
const labels = { LECTURE: '강의', SUMMARY: '정리', PRACTICE: '예제', RECALL: '떠올리기' }
Object.assign(labels, { RELEARN: '다시 보기', SOLVE: '풀이', GRADE: '채점', CORRECT: '오답' })
const form = reactive({
  date: plan.date,
  time: splitScheduleTime(plan.time),
  end: splitScheduleTime(plan.end),
  unitKey: plan.unitKey,
  lecture: plan.entry.lecture,
  title: plan.title,
  todo: [...plan.todo],
})
const dateInput = ref(null)
const problem = ref(null)
const startTime = computed(() => scheduleTimeValue(form.time))
const endTime = computed(() => scheduleTimeValue(form.end))
const lastDate = computed(() => {
  const last = weekBounds(draft.state.startDate).to
  return draft.state.lastDate && draft.state.lastDate < last ? draft.state.lastDate : last
})
const mock = computed(() => draft.state.studyMode === '모의고사')
const canUseLecture = computed(
  () => draft.tracked && !mock.value && !['review', 'general'].includes(form.unitKey),
)
const changesPlan = computed(
  () =>
    form.date !== plan.date ||
    startTime.value !== plan.time ||
    endTime.value !== plan.end ||
    form.unitKey !== plan.unitKey ||
    form.lecture !== plan.entry.lecture,
)

onMounted(() => dateInput.value?.focus())

/**
 * 고친 값 적용
 * 1. 시각과 이름 확인
 * 2. 다른 계획이나 기존 일정과 겹치면 이유와 가까운 빈 시간 안내 후 중단
 * 3. 손대지 않은 이름과 할 일은 자동 문구로 두고 직접 쓴 글만 보관
 */
async function apply() {
  if (draft.busy) return
  problem.value = null
  const title = form.title.trim()
  const minutes = startTime.value && endTime.value && planMinutes(startTime.value, endTime.value)
  if (!minutes || startTime.value === endTime.value)
    return show('시작 시각과 종료 시각을 확인해 주세요.')
  if (!title || Array.from(title).length > PLAN_TITLE_MAX) {
    return show('계획 이름을 1~100자로 적어 주세요.')
  }
  if (form.todo.some((text) => !text.trim())) return show('할 일을 모두 적어 주세요.')

  const period = draftPeriod({ date: form.date, time: startTime.value, end: endTime.value })
  const others = [...draft.existing, ...draft.plans.filter((item) => item.slotId !== plan.slotId)]
  const conflict = others.find((item) => overlaps(period, item))
  if (conflict) {
    const free =
      nextFreeMinute(others, form.date, timeMinutes(startTime.value), minutes) ??
      nextFreeMinute(others, form.date, 0, minutes)
    return show(
      `‘${conflict.name ?? conflict.title}’ (${planTimeLabel(conflict.startsAt, conflict.endsAt)})과 시간이 겹쳐요.`,
      free === null ? null : { start: formatTime(free), minutes },
    )
  }

  const original = draft.originalEntry(plan.slotId)
  const unit =
    form.unitKey === plan.unitKey
      ? plan.entry
      : form.unitKey === original.unitKey
        ? original
        : { activity: form.unitKey === 'review' ? 'REVIEW' : null, resumeMinutes: 0 }
  const todos = { ...plan.entry.todos }
  form.todo.forEach((text, index) => {
    if (text.trim() !== plan.todo[index]) todos[plan.blocks[index].kind] = text.trim()
  })
  try {
    const applied = await draft.update({
      slotId: plan.slotId,
      date: form.date,
      time: startTime.value,
      end: endTime.value,
      unitKey: form.unitKey,
      activity: unit.activity,
      resumeMinutes: unit.resumeMinutes,
      lecture: form.lecture,
      title: title === plan.title ? plan.entry.title : title,
      todos,
    })
    if (applied) emit('applied', form.date)
  } catch (cause) {
    show(errorMessage(cause, '고친 내용을 반영하지 못했어요. 다시 시도해 주세요.'))
  }
}

function show(message, free = null) {
  problem.value = { message, free }
}

async function useFreeTime() {
  const { start, minutes } = problem.value.free
  form.time = splitScheduleTime(start)
  form.end = splitScheduleTime(formatTime((timeMinutes(start) + minutes) % 1440))
  problem.value = null
  await nextTick()
  dateInput.value?.focus()
}
</script>

<template>
  <form class="curriculum-editor" :aria-busy="draft.busy" @submit.prevent="apply">
    <fieldset class="curriculum-editor-fields" :disabled="draft.busy">
      <label class="schedule-field">
        날짜
        <input
          ref="dateInput"
          v-model="form.date"
          type="date"
          :min="draft.state.startDate"
          :max="lastDate"
          required
        />
      </label>
      <ScheduleTimeField
        v-model:period="form.time.period"
        v-model:hour="form.time.hour"
        v-model:minute="form.time.minute"
        label="시작 시각"
      />
      <ScheduleTimeField
        v-model:period="form.end.period"
        v-model:hour="form.end.hour"
        v-model:minute="form.end.minute"
        label="종료 시각"
      />
      <label v-if="draft.tracked" class="schedule-field curriculum-editor-wide">
        과목과 항목
        <select v-model="form.unitKey">
          <template v-if="mock">
            <option v-for="item in draft.state.subjects" :key="item.code" :value="item.code + '-0'">
              {{ item.name }}
            </option>
            <option value="full">전 범위</option>
          </template>
          <template v-else>
            <optgroup v-for="item in draft.state.subjects" :key="item.code" :label="item.name">
              <option
                v-for="(topic, index) in item.topics"
                :key="topic"
                :value="`${item.code}-${index}`"
              >
                {{ topic }}
              </option>
            </optgroup>
          </template>
          <option value="review">이번 주 복습</option>
          <option v-if="plan.unitKey === 'general'" value="general">지난 과제</option>
        </select>
      </label>
      <label v-if="canUseLecture" class="curriculum-editor-check curriculum-editor-wide">
        <input v-model="form.lecture" type="checkbox" /> 추천 강의 넣기
      </label>
      <label class="schedule-field curriculum-editor-wide">
        계획 이름
        <input v-model="form.title" type="text" :maxlength="PLAN_TITLE_MAX * 2" required />
      </label>
      <label
        v-for="(block, index) in plan.blocks ?? []"
        :key="block.kind"
        class="schedule-field curriculum-editor-wide"
      >
        할 일 · {{ labels[block.kind] ?? '이어 하기' }}
        <input v-model="form.todo[index]" type="text" :maxlength="TODO_MAX" required />
      </label>
    </fieldset>
    <p v-if="draft.tracked && changesPlan" class="hint">
      적용하면 강의와 시간 배분을 다시 맞춰요. 직접 쓴 이름과 할 일은 그대로 둬요.
    </p>
    <div v-if="problem" class="schedule-conflict">
      <p role="alert">{{ problem.message }}</p>
      <button v-if="problem.free" class="quiet-button" type="button" @click="useFreeTime">
        {{ problem.free.start }}으로 변경
      </button>
    </div>
    <div class="schedule-actions">
      <button class="quiet-button" type="button" :disabled="draft.busy" @click="emit('cancel')">
        취소
      </button>
      <button class="primary" type="submit" :disabled="draft.busy">
        {{ draft.busy ? '적용 중…' : '적용' }}
      </button>
    </div>
  </form>
</template>

<style scoped>
.curriculum-editor {
  display: grid;
  gap: 8px;
  min-width: 0;
}
.curriculum-editor-fields {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
  gap: 8px;
  min-width: 0;
  margin: 0;
  padding: 0;
  border: 0;
}
.curriculum-editor-wide {
  grid-column: 1 / -1;
}
.curriculum-editor-check {
  display: flex;
  align-items: center;
  gap: 6px;
  min-height: 32px;
}
.curriculum-editor-check input {
  width: auto;
  min-height: 0;
  margin: 0;
}
.curriculum-editor select {
  min-width: 0;
  max-width: 100%;
}
</style>
