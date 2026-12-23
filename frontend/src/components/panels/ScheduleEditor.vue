<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { errorCode, errorMessage } from '@/api/errors'
import { getPlanSeries, savePlan, savePlanSeries } from '@/api/plans'
import { getStudyPlanGuide } from '@/api/studyAgent'
import SubjectField from '@/components/panels/SubjectField.vue'
import { WEEKDAYS, formatTime, shiftDate, timeMinutes } from '@/lib/dates'
import { PLAN_TITLE_MAX } from '@/lib/inputLimits'
import {
  PLAN_COLORS,
  nextFreeMinute,
  planMinutes,
  planTimeLabel,
  scheduleTimeValue,
  splitScheduleTime,
} from '@/lib/plans'
import { materialKey } from '@/lib/studyMaterial'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { useYardStore } from '@/stores/yard'
import ScheduleTimeField from './ScheduleTimeField.vue'
import StudyPlanGuide from './StudyPlanGuide.vue'

const props = defineProps({
  plan: { type: Object, default: null },
  date: { type: String, required: true },
  time: { type: String, default: '' },
  weekPlans: { type: Array, required: true },
  removePlan: { type: Function, required: true },
})
const emit = defineEmits(['cancel', 'saved'])

const journal = useJournalStore()
const subjects = useSubjectStore()
const exams = useExamStore()
const yard = useYardStore()
const item = props.plan
const start = item?.time ?? props.time
const form = reactive({
  name: item?.name ?? '',
  minutes: item?.minutes ?? 50,
  date: item?.date ?? props.date,
  time: splitScheduleTime(start),
  end: splitScheduleTime(item?.end ?? (start && formatTime((timeMinutes(start) + 50) % 1440))),
  subject: item?.subject ?? '',
  exam: item?.exam ?? '',
  colorKey: item?.colorKey ?? 'GREEN',
  repeatType: 'DAILY',
  weekdays: [],
  endsOn: '',
})
const ruleForm = reactive({})
const rule = ref(null)
const ruleLoading = ref(false)
const ruleError = ref('')
const editScope = ref('one')
const repeat = ref(false)
const future = computed(() => editScope.value === 'future')
const recurring = computed(() => future.value || (!item && repeat.value))
const draft = computed(() => (future.value ? ruleForm : form))
const startTime = computed(() => (draft.value.time ? scheduleTimeValue(draft.value.time) : ''))
const endTime = computed(() => (draft.value.end ? scheduleTimeValue(draft.value.end) : ''))
const linked = computed(() => (future.value ? rule.value : item))
const availableExams = computed(() =>
  exams.items.filter((exam) => exam.examDate >= journal.focusToday()),
)
const linkedExam = computed(() => {
  const id = linked.value?.examId
  if (!id || availableExams.value.some((exam) => exam.id === id)) return null
  return { id, name: linked.value.examName ?? '이전에 연결한 시험' }
})
const conflict = ref(null)
const confirmDelete = ref(false)
const deleteLabel = computed(() => (future.value ? '이후 일정 삭제' : '삭제'))
const deleteFrom = ref('')
const nameInput = ref(null)
const timeInput = ref(null)
const deleteConfirmButton = ref(null)
const deleteButton = ref(null)
const saving = ref(false)
let active = true

const study = ref(null)

onMounted(() => {
  nameInput.value?.focus()
  if (item?.id && !item.seriesId) void loadStudy()
})

// 학습 에이전트로 담은 계획이면 강의와 할 일을 함께 보여 줍니다. 실패해도 일정 수정은 할 수 있습니다.
async function loadStudy() {
  try {
    const found = await getStudyPlanGuide(item.id)
    if (active) study.value = found
  } catch {
    // 안내만 생략합니다.
  }
}
onBeforeUnmount(() => (active = false))

// 반복 규칙의 버전과 원래 기간을 받아 이후 모두 수정 폼을 준비합니다.
async function loadRule() {
  ruleLoading.value = true
  ruleError.value = ''
  try {
    const value = await getPlanSeries(item.seriesId)
    if (!active) return
    rule.value = value
    Object.assign(ruleForm, {
      name: value.title,
      minutes: value.targetMinutes,
      date: value.startsOn,
      time: splitScheduleTime(value.startTime.slice(0, 5)),
      end: splitScheduleTime(value.endTime.slice(0, 5)),
      subject: value.subjectName ?? '',
      exam: value.examId ?? '',
      colorKey: value.colorKey,
      repeatType: value.repeatType,
      weekdays: [...value.weekdays],
      endsOn: value.endsOn,
    })
  } catch (cause) {
    if (active) ruleError.value = errorMessage(cause, '반복 규칙을 불러오지 못했어요.')
  } finally {
    ruleLoading.value = false
  }
}

watch(future, (enabled) => {
  conflict.value = null
  if (enabled && !rule.value && !ruleLoading.value) void loadRule()
})

function onInput(event) {
  event.target.setCustomValidity?.('')
  conflict.value = null
}

function showError(message) {
  conflict.value = { message, suggestion: null }
}

function showSaveError(cause, values, duration) {
  const overlap = cause?.response?.data?.error?.details
  if (errorCode(cause) !== 'PLAN_OVERLAP' || !overlap) {
    showError(errorMessage(cause, '계획을 저장하지 못했어요.'))
    return
  }
  const otherPlans = [...props.weekPlans.filter((plan) => plan.id !== item?.id), overlap]
  const minute =
    nextFreeMinute(otherPlans, values.date, timeMinutes(values.time), duration) ??
    nextFreeMinute(otherPlans, values.date, 0, duration)
  conflict.value = {
    message: `‘${overlap.title}’ (${planTimeLabel(overlap.startsAt, overlap.endsAt)})과 시간이 겹쳐요.`,
    suggestion: minute === null ? null : formatTime(minute),
  }
}

async function submit() {
  if (saving.value || confirmDelete.value || (future.value && !rule.value)) return
  const values = { ...draft.value, time: startTime.value, end: endTime.value }
  const title = values.name.trim()
  const duration = planMinutes(values.time, values.end)
  const targetMinutes = Number(values.minutes)
  if (!title || Array.from(title).length > PLAN_TITLE_MAX) {
    nameInput.value.setCustomValidity(
      title ? '계획 이름을 100자까지 적어 주세요.' : '할 일을 적어 주세요.',
    )
    nameInput.value.reportValidity()
    return
  }
  if (!duration) return showError('시작 시각과 종료 시각을 확인해 주세요.')
  if (targetMinutes > duration) return showError('목표 순공은 일정 시간 안에서 정해 주세요.')
  if (recurring.value && values.repeatType === 'WEEKLY' && !values.weekdays.length) {
    return showError('반복할 요일을 골라 주세요.')
  }

  const subject = values.subject.trim()
  const subjectId =
    subject === linked.value?.subjectName && linked.value?.subjectId
      ? linked.value.subjectId
      : subjects.items.find(({ name }) => name === subject)?.id
  const details = {
    title,
    colorKey: values.colorKey,
    startTime: values.time,
    endTime: values.end,
    targetMinutes,
    ...(subjectId
      ? { subjectId }
      : subject && subject !== FREE_TRAINING
        ? { subjectName: subject }
        : {}),
    ...(values.exam ? { examId: values.exam } : {}),
  }
  saving.value = true
  conflict.value = null
  try {
    if (recurring.value) {
      const { skippedDates } = await savePlanSeries(future.value ? item.seriesId : null, {
        ...(future.value ? { version: rule.value.version } : { startsOn: values.date }),
        endsOn: values.endsOn,
        repeatType: values.repeatType,
        weekdays: values.repeatType === 'WEEKLY' ? values.weekdays : [],
        details,
      })
      if (active) emit('saved', { date: future.value ? undefined : values.date, skippedDates })
    } else {
      await savePlan(item?.id, {
        date: values.date,
        ...(item ? { version: item.version } : {}),
        details,
      })
      if (active) emit('saved', { date: values.date })
    }
    if (details.subjectName) void subjects.refresh()
  } catch (cause) {
    if (active) showSaveError(cause, values, duration)
  } finally {
    saving.value = false
  }
}

async function useFreeTime() {
  const suggestion = conflict.value?.suggestion
  if (!suggestion) return
  const duration = planMinutes(startTime.value, endTime.value)
  draft.value.time = splitScheduleTime(suggestion)
  draft.value.end = splitScheduleTime(formatTime((timeMinutes(suggestion) + duration) % 1440))
  conflict.value = null
  await nextTick()
  timeInput.value?.focus()
}

async function askDelete() {
  if (future.value) {
    const today = journal.focusToday()
    deleteFrom.value = shiftDate(item.date > today ? item.date : today, 1)
  }
  confirmDelete.value = true
  conflict.value = null
  await nextTick()
  deleteConfirmButton.value?.focus()
}

async function cancelDelete() {
  confirmDelete.value = false
  conflict.value = null
  await nextTick()
  deleteButton.value?.focus()
}

async function remove() {
  if (saving.value) return
  saving.value = true
  conflict.value = null
  try {
    const target = future.value
      ? { id: item.seriesId, version: rule.value.version, afterPlanId: item.id }
      : { id: item.id, version: item.version }
    await props.removePlan(target)
  } catch (cause) {
    if (active) showError(errorMessage(cause, '계획을 삭제하지 못했어요.'))
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <form
    id="schedule-form"
    class="panel-form schedule-form"
    :aria-busy="saving || ruleLoading"
    @submit.prevent="submit"
    @input="onInput"
  >
    <h4 class="journal-editor-title">{{ item ? '계획 수정' : '계획 추가' }}</h4>
    <details v-if="study" class="schedule-study" open>
      <summary>
        공부할 내용<template v-if="study.guide.focus"> · {{ study.guide.focus }}</template>
      </summary>
      <StudyPlanGuide
        :stage="study.stage"
        :unit-key="materialKey(study)"
        :blocks="study.guide.blocks"
        :todo="study.guide.todo"
        :check="study.guide.check"
        :lecture="study.lecture"
        :references="study.guide.references"
      />
    </details>
    <fieldset
      v-if="item?.seriesId && !item.seriesStopped"
      class="schedule-options"
      :disabled="saving || confirmDelete"
    >
      <legend>수정 범위</legend>
      <label><input v-model="editScope" type="radio" value="one" /> 이 날만 고치기</label>
      <label><input v-model="editScope" type="radio" value="future" /> 이후 모두 고치기</label>
    </fieldset>

    <p v-if="future && ruleLoading" class="journal-empty" role="status">
      반복 규칙을 불러오는 중이에요.
    </p>
    <p v-if="future && ruleError" class="hint" role="alert">
      {{ ruleError }}
      <button class="side-text-button" type="button" @click="loadRule">다시 불러오기</button>
    </p>
    <fieldset
      v-if="!future || rule"
      class="schedule-edit-fields"
      :disabled="saving || confirmDelete"
    >
      <div class="schedule-plan-identity">
        <label class="schedule-field">
          계획 이름
          <input
            ref="nameInput"
            v-model="draft.name"
            name="name"
            :maxlength="PLAN_TITLE_MAX * 2"
            required
          />
        </label>
        <label class="schedule-field">
          목표 순공 (분)
          <input
            v-model.number="draft.minutes"
            name="minutes"
            type="number"
            min="1"
            max="1440"
            required
          />
        </label>
      </div>
      <label class="schedule-field">
        {{ recurring ? '시작일' : '날짜' }}
        <input v-model="draft.date" name="date" type="date" :disabled="future" required />
      </label>
      <ScheduleTimeField
        ref="timeInput"
        v-model:period="draft.time.period"
        v-model:hour="draft.time.hour"
        v-model:minute="draft.time.minute"
        label="시작 시각"
      />
      <ScheduleTimeField
        v-model:period="draft.end.period"
        v-model:hour="draft.end.hour"
        v-model:minute="draft.end.minute"
        label="종료 시각"
      />
      <p
        v-if="startTime && endTime && endTime <= startTime && planMinutes(startTime, endTime)"
        class="hint"
      >
        다음 날 {{ endTime }}에 끝나요.
      </p>
      <SubjectField v-model="draft.subject" :disabled="saving || confirmDelete" />
      <label class="schedule-field">
        준비하는 시험 (선택)
        <select v-model="draft.exam" name="exam">
          <option value="">선택 안 함</option>
          <option v-for="exam in availableExams" :key="exam.id" :value="exam.id">
            {{ exam.name }}
          </option>
          <option v-if="linkedExam" :value="linkedExam.id">{{ linkedExam.name }}</option>
        </select>
      </label>
      <label class="schedule-field">
        계획 색
        <select v-model="draft.colorKey" name="colorKey">
          <option v-for="(color, key) in PLAN_COLORS" :key="key" :value="key">
            {{ color.label }}
          </option>
        </select>
      </label>
      <label v-if="!item" class="schedule-toggle"
        ><input v-model="repeat" type="checkbox" /> 반복</label
      >
      <template v-if="recurring">
        <label class="schedule-field">
          반복 방식
          <select v-model="draft.repeatType" name="repeatType">
            <option value="DAILY">매일</option>
            <option value="WEEKLY">매주</option>
          </select>
        </label>
        <fieldset v-if="draft.repeatType === 'WEEKLY'" class="schedule-options">
          <legend>반복 요일</legend>
          <label v-for="(day, index) in WEEKDAYS" :key="day">
            <input v-model="draft.weekdays" type="checkbox" :value="index + 1" /> {{ day }}
          </label>
        </fieldset>
        <label class="schedule-field">
          반복 종료일
          <input
            v-model="draft.endsOn"
            name="endsOn"
            type="date"
            :min="draft.date"
            :max="draft.date ? shiftDate(draft.date, 365) : undefined"
            required
          />
        </label>
      </template>
    </fieldset>

    <div v-if="conflict" class="schedule-conflict">
      <p role="alert">{{ conflict.message }}</p>
      <button
        v-if="conflict.suggestion"
        class="quiet-button"
        type="button"
        data-action="use-free-time"
        @click="useFreeTime"
      >
        {{ conflict.suggestion }}으로 변경
      </button>
    </div>
    <div class="schedule-actions">
      <button
        v-if="item"
        ref="deleteButton"
        class="quiet-button"
        type="button"
        data-action="ask-delete-plan"
        :disabled="saving || confirmDelete || (future ? !rule : !item.canDelete)"
        @click="askDelete"
      >
        {{ deleteLabel }}
      </button>
      <button
        class="quiet-button"
        type="button"
        data-schedule-back
        :disabled="saving"
        @click="emit('cancel')"
      >
        취소
      </button>
      <button
        v-if="item && !future"
        class="quiet-button"
        type="button"
        data-open="prepare"
        :disabled="saving || confirmDelete"
        @click="yard.openPanel('prepare', { plan: item })"
      >
        폐관 준비
      </button>
      <button
        class="primary"
        type="submit"
        :disabled="saving || confirmDelete || (future && !rule)"
      >
        저장
      </button>
    </div>
    <p v-if="item && !future && !item.canDelete" class="hint">
      지난 반복 계획이나 이미 수련한 계획은 삭제할 수 없어요.
    </p>
    <div v-if="confirmDelete" class="schedule-delete">
      <p v-if="future">
        {{ deleteFrom }}부터 반복 일정을 삭제할까요? 따로 수정한 계획과 수련 기록이 연결된 계획은
        남아요.
      </p>
      <p v-else>
        {{ item.seriesId ? '이 날만 지울까요?' : '계획을 삭제할까요?' }}
        이미 남긴 수련 기록은 수련록에서 볼 수 있어요.
      </p>
      <button
        ref="deleteConfirmButton"
        class="quiet-button"
        type="button"
        data-action="cancel-delete-plan"
        :disabled="saving"
        @click="cancelDelete"
      >
        취소
      </button>
      <button
        class="primary"
        type="button"
        data-action="delete-plan"
        :disabled="saving"
        @click="remove"
      >
        {{ deleteLabel }}
      </button>
    </div>
  </form>
</template>

<style scoped>
.schedule-edit-fields {
  display: grid;
  gap: 8px;
  min-width: 0;
  padding: 0;
  margin: 0;
  border: 0;
}

.schedule-study {
  min-width: 0;
  padding: 8px 10px;
  border: 1px solid var(--line);
}

.schedule-study summary {
  margin-block-end: 6px;
  cursor: pointer;
}

.schedule-options {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 12px;
  min-width: 0;
  padding: 6px 8px;
  margin: 0;
  border: 1px solid var(--line);
}

.schedule-options label,
.schedule-toggle {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.schedule-form :is(input[type='checkbox'], input[type='radio']) {
  width: auto;
  min-height: 0;
  margin: 0;
}
</style>
