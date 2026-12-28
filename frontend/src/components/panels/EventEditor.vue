<script setup>
// 달력 일정의 추가·수정·삭제 대화상자
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { errorCode, errorMessage } from '@/api/errors'
import { createEvent, deleteEvent, updateEvent } from '@/api/events'
import { EVENT_COLORS, REPEAT_LABELS, minutesBetween, repeatLabel, shiftTime } from '@/lib/events'
import { WEEKDAYS, localDate, longDayFormatter, shiftDate } from '@/lib/dates'
import { EVENT_TITLE_MAX } from '@/lib/inputLimits'

const MAX_DAYS = 365
const DEFAULT_REPEAT_DAYS = 90
const DEFAULT_MINUTES = 60

const emit = defineEmits(['changed', 'stale'])

const dialog = ref(null)
const titleInput = ref(null)
const askDialog = ref(null)
const event = ref(null)
const saving = ref(false)
// 범위를 묻는 창이 처리할 일: save, delete, 닫혀 있으면 빈 문자열
const asking = ref('')
const error = ref('')
const form = reactive({})
const heading = computed(() => (event.value ? '일정 수정' : '일정 추가'))
const recurring = computed(() => Boolean(event.value?.repeat))
const ruleChanged = computed(() => {
  const before = event.value?.repeat
  if (!before) return false
  if (form.repeatType !== before.type || form.endsOn !== before.endsOn) return true
  return before.type === 'WEEKLY' && [...form.weekdays].sort().join() !== before.weekdays.join()
})
const question = computed(() => {
  const removing = asking.value === 'delete'
  const verb = removing ? '삭제' : '저장'
  const choice = {
    note: '',
    one: recurring.value ? `이 일정만 ${verb}` : verb,
    following: recurring.value ? `이 일정부터 이후 모두 ${verb}` : '',
  }
  if (removing) {
    return {
      ...choice,
      title: recurring.value ? '반복 일정을 어떻게 삭제할까요?' : '이 일정을 삭제할까요?',
    }
  }
  if (!ruleChanged.value) return { ...choice, title: '반복 일정을 어떻게 수정할까요?' }
  if (form.repeatType) {
    return {
      ...choice,
      title: '바뀐 반복을 저장할까요?',
      note: '반복을 바꾸면 이 일정부터 이후 일정에 모두 적용돼요.',
      one: '',
    }
  }
  return {
    title: '반복을 없앨까요?',
    note: '이 일정만 남고 이후 반복 일정은 모두 지워져요.',
    one: '',
    following: '반복 없애기',
  }
})

// ------------------------------------------------------------
// 1. 열기와 닫기
// ------------------------------------------------------------

/**
 * 편집기 열기
 * 1. 기존 일정이면 저장된 값, 새 일정이면 전달받은 날짜와 시각으로 입력값 준비
 * 2. 시각 없이 저장된 일정이면 오전 9시부터 한 시간으로 채움
 * 3. 새 일정이면 제목 입력칸에 초점
 */
async function open(current, start) {
  event.value = current
  const begin = current
    ? { date: current.startDate, time: current.startTime?.slice(0, 5) ?? '09:00' }
    : start
  const finish = current?.endTime
    ? { date: current.endDate, time: current.endTime.slice(0, 5) }
    : { ...shiftTime(begin, DEFAULT_MINUTES), ...(current && { date: current.endDate }) }
  Object.assign(form, {
    title: current?.title ?? '',
    colorKey: current?.colorKey ?? 'GREEN',
    start: begin,
    end: finish,
    repeatType: current?.repeat?.type ?? '',
    weekdays: [...(current?.repeat?.weekdays ?? [])],
    endsOn: current?.repeat?.endsOn ?? shiftDate(begin.date, DEFAULT_REPEAT_DAYS),
  })
  error.value = ''
  if (!dialog.value.open) dialog.value.showModal()
  await nextTick()
  if (!current) titleInput.value?.focus()
}

function close() {
  if (!saving.value) dialog.value?.close()
}

function closeAsk() {
  if (!saving.value) askDialog.value?.close()
}

/** 1. 대화상자 바깥을 누르면 닫기, 묻는 창이면 그 창만 닫기 */
function onClick(click) {
  const { target, clientX: x, clientY: y } = click
  if (target !== dialog.value && target !== askDialog.value) return
  const { left, right, top, bottom } = target.getBoundingClientRect()
  if (x >= left && x <= right && y >= top && y <= bottom) return
  if (target === dialog.value) close()
  else closeAsk()
}

// ------------------------------------------------------------
// 2. 입력
// ------------------------------------------------------------

/**
 * 시작 날짜·시각 변경
 * 1. 비운 값은 무시
 * 2. 종료를 같은 길이만큼 이동
 * 3. 새로 만드는 반복이면 종료일이 시작일보다 빠를 때 다시 계산, 저장된 반복 규칙은 유지
 */
function changeStart(change) {
  const [value] = Object.values(change)
  if (!value) return
  const length = Math.max(minutesBetween(form.start, form.end), 0)
  form.start = { ...form.start, ...change }
  form.end = shiftTime(form.start, length)
  if (!recurring.value && form.endsOn < form.start.date) {
    form.endsOn = shiftDate(form.start.date, DEFAULT_REPEAT_DAYS)
  }
}

function changeEnd(change) {
  const [value] = Object.values(change)
  if (value) form.end = { ...form.end, ...change }
}

watch(
  () => form.repeatType,
  (type) => {
    if (type !== 'WEEKLY' || form.weekdays.length) return
    form.weekdays = [localDate(form.start.date).getDay() || 7]
  },
)

/** 1. 이름과 시각에서 저장할 수 없는 이유 반환, 문제가 없으면 빈 문자열 */
function problem() {
  if (!form.title.trim()) return '일정 이름을 적어 주세요.'
  if (minutesBetween(form.start, form.end) <= 0) return '종료가 시작보다 늦어야 해요.'
  return ''
}

/** 1. 반복 규칙에서 저장할 수 없는 이유 반환, 문제가 없으면 빈 문자열 */
function ruleProblem() {
  if (!form.repeatType) return ''
  if (form.repeatType === 'WEEKLY' && !form.weekdays.length) return '반복할 요일을 골라 주세요.'
  if (!form.endsOn || form.endsOn < form.start.date) return '반복 종료일이 시작일보다 빨라요.'
  return ''
}

// ------------------------------------------------------------
// 3. 저장과 삭제
// ------------------------------------------------------------

/**
 * 저장할 반복 규칙
 * 1. 반복 일정 하나만 고치거나 반복이 없으면 규칙 제외
 * 2. 요일은 그대로 두고 날짜만 다른 요일로 옮겼으면 반복 요일도 함께 이동
 */
function repeatRule(scope) {
  const { repeatType: type, endsOn } = form
  if (!type || (recurring.value && scope === 'ONE')) return null
  if (type !== 'WEEKLY') return { type, weekdays: [], endsOn }
  if (!recurring.value || ruleChanged.value) return { type, weekdays: form.weekdays, endsOn }
  const [from, to] = [event.value.startDate, form.start.date].map(
    (date) => localDate(date).getDay() || 7,
  )
  const weekdays = form.weekdays.map((day) => (day === from ? to : day))
  return { type, weekdays: [...new Set(weekdays)].sort(), endsOn }
}

/** 1. 입력값을 서버 형식으로 변환 */
function body(scope) {
  const { title, colorKey, start, end } = form
  return {
    title: title.trim(),
    colorKey,
    allDay: false,
    startDate: start.date,
    endDate: end.date,
    startTime: start.time,
    endTime: end.time,
    alarm: true,
    repeat: repeatRule(scope),
    version: event.value?.version,
  }
}

/**
 * 서버 변경 요청
 * 1. 성공하면 닫고 표시할 날짜와 안내 전달
 * 2. 다른 곳에서 바뀌었거나 지워진 일정이면 닫고 목록을 다시 불러오게 알림
 * 3. 그 밖의 오류는 입력을 유지한 채 안내
 */
async function send(request, message) {
  if (saving.value) return
  saving.value = true
  error.value = ''
  try {
    const saved = await request()
    askDialog.value?.close()
    dialog.value?.close()
    emit('changed', { date: saved?.startDate, message })
  } catch (cause) {
    const text = errorMessage(cause, '일정을 저장하지 못했어요. 다시 시도해 주세요.')
    if (['CONCURRENT_MODIFICATION', 'EVENT_NOT_FOUND'].includes(errorCode(cause))) {
      askDialog.value?.close()
      dialog.value?.close()
      emit('stale', text)
    } else {
      error.value = text
    }
  } finally {
    saving.value = false
  }
}

/**
 * 저장 버튼
 * 1. 입력에 문제가 있으면 안내하고 중단
 * 2. 반복 일정이면 어디까지 저장할지 묻는 창 열기
 * 3. 그 밖의 일정은 바로 저장
 */
function save() {
  error.value = problem() || (!recurring.value || ruleChanged.value ? ruleProblem() : '')
  if (error.value) return
  if (recurring.value) return ask('save')
  return store('ONE')
}

function store(scope) {
  const current = event.value
  return send(
    () => (current ? updateEvent(current.id, scope, body(scope)) : createEvent(body(scope))),
    '일정을 저장했어요.',
  )
}

function remove(scope) {
  const { id, version } = event.value
  return send(() => deleteEvent(id, scope, version), '일정을 삭제했어요.')
}

/** 1. 삭제할지, 반복 일정이면 어디까지 적용할지 묻는 창 열기 */
function ask(action) {
  error.value = ''
  asking.value = action
  askDialog.value.showModal()
}

/** 1. 고른 범위로 삭제 또는 저장, 이후까지 저장할 수 없는 반복 규칙이면 안내 */
function answer(scope) {
  if (asking.value === 'delete') return remove(scope)
  error.value = scope === 'FOLLOWING' ? ruleProblem() : ''
  if (!error.value) return store(scope)
}

function onAskClose() {
  asking.value = ''
  error.value = ''
}

defineExpose({ open })
</script>

<template>
  <dialog
    ref="dialog"
    class="panel event-editor"
    aria-labelledby="event-editor-title"
    @cancel.prevent="close"
    @click="onClick"
  >
    <header class="panel-heading">
      <h2 id="event-editor-title">{{ heading }}</h2>
      <button class="close-button" type="button" aria-label="일정 창 닫기" @click="close">
        <svg viewBox="0 0 18 18" aria-hidden="true"><path d="M2 2 16 16M16 2 2 16" /></svg>
      </button>
    </header>
    <form v-if="form.start" class="panel-content" novalidate @submit.prevent="save">
      <fieldset class="event-fields" :disabled="saving">
        <label class="schedule-field">
          일정 이름
          <input ref="titleInput" v-model="form.title" name="title" :maxlength="EVENT_TITLE_MAX" />
        </label>
        <fieldset
          v-for="[key, label, change] in [
            ['start', '시작', changeStart],
            ['end', '종료', changeEnd],
          ]"
          :key="key"
          class="event-when"
        >
          <legend>{{ label }}</legend>
          <input
            type="date"
            :name="key + 'Date'"
            :value="form[key].date"
            :min="key === 'end' ? form.start.date : undefined"
            :aria-label="label + ' 날짜'"
            @change="change({ date: $event.target.value })"
          />
          <input
            type="time"
            :name="key + 'Time'"
            :value="form[key].time"
            :aria-label="label + ' 시각'"
            @change="change({ time: $event.target.value.slice(0, 5) })"
          />
        </fieldset>
        <fieldset class="event-colors">
          <legend>색</legend>
          <div>
            <label v-for="(color, key) in EVENT_COLORS" :key="key" :title="color.label">
              <input v-model="form.colorKey" type="radio" name="color" :value="key" />
              <span :style="{ '--event-accent': color.accent }"></span>
              <span class="visually-hidden">{{ color.label }}</span>
            </label>
          </div>
        </fieldset>
        <label class="schedule-field">
          반복
          <select v-model="form.repeatType" name="repeat">
            <option value="">반복 안 함</option>
            <option v-for="(label, type) in REPEAT_LABELS" :key="type" :value="type">
              {{ label }}
            </option>
          </select>
        </label>
        <div
          v-if="form.repeatType === 'WEEKLY'"
          class="event-weekdays"
          role="group"
          aria-label="반복 요일"
        >
          <label v-for="(day, index) in WEEKDAYS" :key="day">
            <input v-model="form.weekdays" type="checkbox" :value="index + 1" />
            <span>{{ day }}</span>
          </label>
        </div>
        <label v-if="form.repeatType" class="schedule-field">
          반복 종료일 (최대 1년)
          <input
            v-model="form.endsOn"
            type="date"
            name="endsOn"
            :min="form.start.date"
            :max="shiftDate(form.start.date, MAX_DAYS)"
          />
        </label>
      </fieldset>
      <p v-if="error && !asking" class="hint event-error" role="alert">{{ error }}</p>
      <div class="event-actions">
        <button
          v-if="event"
          class="quiet-button"
          type="button"
          data-action="ask-delete"
          :disabled="saving"
          @click="ask('delete')"
        >
          삭제
        </button>
        <button class="primary" type="submit" :disabled="saving">
          {{ saving ? '저장 중…' : '저장' }}
        </button>
      </div>
    </form>
    <dialog
      ref="askDialog"
      class="panel event-ask"
      aria-labelledby="event-ask-title"
      @cancel.prevent="closeAsk"
      @close="onAskClose"
    >
      <h2 id="event-ask-title">{{ question.title }}</h2>
      <p v-if="event" class="event-ask-target">
        <strong>{{ event.title }}</strong>
        {{ longDayFormatter.format(localDate(event.startDate)) }}
        {{ recurring ? ' · ' + repeatLabel(event.repeat) : '' }}
      </p>
      <p v-if="question.note" class="event-ask-note">{{ question.note }}</p>
      <p v-if="error" class="hint event-error" role="alert">{{ error }}</p>
      <div
        class="event-ask-actions"
        :class="{ 'event-ask-choices': question.one && question.following }"
      >
        <button class="quiet-button" type="button" autofocus :disabled="saving" @click="closeAsk">
          취소
        </button>
        <button
          v-if="question.one"
          class="primary"
          type="button"
          data-action="answer-one"
          :disabled="saving"
          @click="answer('ONE')"
        >
          {{ question.one }}
        </button>
        <button
          v-if="question.following"
          class="primary"
          type="button"
          data-action="answer-following"
          :disabled="saving"
          @click="answer('FOLLOWING')"
        >
          {{ question.following }}
        </button>
      </div>
    </dialog>
  </dialog>
</template>

<style scoped>
.event-fields,
.event-when,
.event-colors {
  min-width: 0;
  margin: 0;
  padding: 0;
  border: 0;
}
.event-fields {
  display: grid;
  gap: 12px;
}
.event-when legend,
.event-colors legend {
  margin-bottom: 4px;
  padding: 0;
  color: var(--soft);
}
.event-when {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr);
  gap: 8px;
}
@media (max-width: 359px) {
  .event-when {
    grid-template-columns: minmax(0, 1fr);
  }
}
.event-colors div {
  display: grid;
  grid-template-columns: repeat(8, minmax(0, 1fr));
}
.event-colors label {
  position: relative;
  display: grid;
  place-items: center;
  height: 40px;
  cursor: pointer;
}
.event-colors input,
.event-weekdays input {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  opacity: 0;
  cursor: pointer;
}
.event-colors span:not(.visually-hidden) {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: var(--event-accent);
}
.event-colors input:checked + span {
  box-shadow:
    0 0 0 2px #fff5e5,
    0 0 0 4px var(--event-accent);
}
.event-weekdays {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 4px;
}
.event-weekdays label {
  position: relative;
  display: grid;
}
.event-weekdays span {
  display: grid;
  place-items: center;
  min-height: 40px;
  border: 1px solid var(--line);
  border-radius: 6px;
}
.event-weekdays input:checked + span {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  color: #fff6e4;
}
.event-colors input:focus-visible + span,
.event-weekdays input:focus-visible + span {
  outline: 2px solid #83422c;
  outline-offset: 5px;
}
.event-weekdays input:focus-visible + span {
  outline-offset: 1px;
}
.event-error {
  margin: 0;
  color: #873a2e;
}
.event-actions {
  display: flex;
  gap: 8px;
}
.event-actions button,
.event-ask-actions button {
  flex: 1;
}
.event-ask[open] {
  gap: 12px;
}
.event-ask h2 {
  margin: 0;
  font: 700 19px/1.4 var(--serif);
}
.event-ask-target,
.event-ask-note {
  margin: 0;
}
.event-ask-target {
  color: var(--soft);
}
.event-ask-target strong {
  display: block;
  color: var(--ink);
  overflow-wrap: anywhere;
}
.event-ask-actions {
  display: flex;
  gap: 8px;
}
/* 고를 것이 셋이면 세로로 두고 취소를 맨 아래에 둔다. */
.event-ask-choices {
  flex-direction: column;
}
.event-ask-choices .quiet-button {
  order: 1;
}
.visually-hidden {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip-path: inset(50%);
}
</style>
