<script setup>
// 수련 일정 오른쪽의 계획 추가·수정 폼이에요. 겹치는 일정이 있으면 비어 있는 시각을 제안해요.
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import SubjectField from '@/components/panels/SubjectField.vue'
import { endMinutes, formatTime, timeMinutes } from '@/lib/dates'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { useYardStore } from '@/stores/yard'
import { PLAN_TITLE_MAX } from '@/lib/inputLimits'

const props = defineProps({
  plan: { type: Object, default: null },
  date: { type: String, required: true },
  time: { type: String, default: '' },
})
const emit = defineEmits(['cancel', 'saved', 'deleted', 'delete-failed'])

const journal = useJournalStore()
const subjects = useSubjectStore()
const yard = useYardStore()

const start = props.plan?.time ?? props.time
const form = reactive({
  name: props.plan?.name ?? '',
  minutes: props.plan?.minutes ?? 50,
  date: props.plan?.date ?? props.date,
  time: start,
  end: props.plan ? journal.planEnd(props.plan) : formatTime(timeMinutes(start) + 50),
  subject: props.plan?.subject ?? '',
  exam: props.plan?.exam ?? '',
})
const linkedExam = computed(() => {
  const id = props.plan?.exam
  if (!id || journal.upcomingExamOptions.some((exam) => exam.id === id)) return null
  return { id, name: journal.examName(id, props.plan.examName) ?? '이전에 연결한 시험' }
})
const conflict = ref(null)
const confirmDelete = ref(false)
const nameInput = ref(null)
const timeInput = ref(null)
const deleteConfirmButton = ref(null)
const deleteButton = ref(null)
const saving = ref(false)
let active = true

onMounted(() => nameInput.value?.focus())
onBeforeUnmount(() => (active = false))

function onInput(event) {
  event.target.setCustomValidity?.('')
  conflict.value = null
}

function showValidation(result) {
  if (result.nameError) {
    nameInput.value.setCustomValidity(result.nameError)
    nameInput.value.reportValidity()
  } else {
    conflict.value = result.conflict
  }
}

async function submit() {
  if (saving.value) return
  const draft = { ...form }
  const id = props.plan?.id ?? ''
  const validation = journal.validatePlan(draft, id)
  if (!validation.ok) return showValidation(validation)

  saving.value = true
  try {
    const linked = await subjects.link(draft.subject)
    if (!active) return
    const result = journal.submitPlan({ ...draft, ...linked }, id)
    if (!result.ok) return showValidation(result)
    emit('saved', result.plan)
  } catch (cause) {
    conflict.value = { message: errorMessage(cause, '과목을 연결하지 못했어요.'), suggestion: null }
  } finally {
    saving.value = false
  }
}

async function useFreeTime() {
  const suggestion = conflict.value?.suggestion
  if (!suggestion) return
  const length = Math.max(1, endMinutes(form.end) - timeMinutes(form.time))
  form.time = suggestion
  form.end = formatTime(Math.min(1440, timeMinutes(suggestion) + length))
  conflict.value = null
  await nextTick()
  timeInput.value?.focus()
}

async function askDelete() {
  confirmDelete.value = true
  await nextTick()
  deleteConfirmButton.value?.focus()
}

async function cancelDelete() {
  confirmDelete.value = false
  await nextTick()
  deleteButton.value?.focus()
}

function remove() {
  if (journal.removePlan(props.plan.id)) emit('deleted')
  else emit('delete-failed')
}
</script>

<template>
  <form
    id="schedule-form"
    class="panel-form schedule-form"
    @submit.prevent="submit"
    @input="onInput"
  >
    <h4 class="journal-editor-title">{{ plan ? '계획 수정' : '계획 추가' }}</h4>
    <div class="schedule-plan-identity">
      <label class="schedule-field"
        >계획 이름<input
          ref="nameInput"
          v-model="form.name"
          name="name"
          :maxlength="PLAN_TITLE_MAX"
          required
      /></label>
      <label class="schedule-field"
        >목표 순공 (분)<input
          v-model="form.minutes"
          name="minutes"
          type="number"
          min="1"
          max="180"
          required
      /></label>
    </div>
    <div class="schedule-when">
      <label class="schedule-field"
        >날짜<input v-model="form.date" name="date" type="date" required
      /></label>
      <label class="schedule-field"
        >시작 시각<input ref="timeInput" v-model="form.time" name="time" type="time" required
      /></label>
      <label class="schedule-field"
        >종료 시각<input v-model="form.end" name="end" type="time" required
      /></label>
    </div>
    <SubjectField v-model="form.subject" :disabled="saving" />
    <label class="schedule-field"
      >준비하는 시험 (선택)<select v-model="form.exam" name="exam">
        <option value="">선택 안 함</option>
        <option v-for="exam in journal.upcomingExamOptions" :key="exam.id" :value="exam.id">
          {{ exam.name }}
        </option>
        <option v-if="linkedExam" :value="linkedExam.id">{{ linkedExam.name }}</option>
      </select></label
    >
    <div class="schedule-conflict" :hidden="!conflict">
      <p role="alert">{{ conflict?.message }}</p>
      <button
        class="quiet-button"
        type="button"
        data-action="use-free-time"
        :value="conflict?.suggestion ?? ''"
        :hidden="!conflict?.suggestion"
        @click="useFreeTime"
      >
        {{ conflict?.suggestion }}으로 변경
      </button>
    </div>
    <div class="schedule-actions">
      <button
        ref="deleteButton"
        class="quiet-button"
        type="button"
        data-action="ask-delete-plan"
        :hidden="!plan"
        :disabled="saving"
        @click="askDelete"
      >
        삭제
      </button>
      <button class="quiet-button" type="button" data-schedule-back @click="emit('cancel')">
        취소
      </button>
      <button
        class="quiet-button"
        type="button"
        data-open="prepare"
        :hidden="!plan"
        :disabled="saving"
        @click="yard.openPanel('prepare', { plan: plan.id })"
      >
        폐관 준비
      </button>
      <button class="primary" type="submit" :disabled="saving">저장</button>
    </div>
    <div class="schedule-delete" :hidden="!confirmDelete">
      <p>계획을 삭제할까요? 이미 남긴 수련 기록은 수련록에서 볼 수 있어요.</p>
      <button
        ref="deleteConfirmButton"
        class="quiet-button"
        type="button"
        data-action="cancel-delete-plan"
        @click="cancelDelete"
      >
        취소
      </button>
      <button class="primary" type="button" data-action="delete-plan" @click="remove">삭제</button>
    </div>
  </form>
</template>
