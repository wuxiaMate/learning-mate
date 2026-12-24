<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { editRecord } from '@/api/records'
import SubjectField from '@/components/panels/SubjectField.vue'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { SESSION_TITLE_MAX } from '@/lib/inputLimits'

const props = defineProps({
  index: { type: Number, required: true },
  record: { type: Object, default: null },
})
const emit = defineEmits(['cancel', 'saved'])
const journal = useJournalStore()
const subjects = useSubjectStore()

const record = computed(() => props.record ?? journal.records[props.index])
const form = reactive({
  note: record.value?.note ?? '',
  name: record.value?.name ?? '',
  subject: record.value?.subject ?? '',
  exam: record.value?.exam ?? '',
})
const legacyExam = computed(
  () => record.value?.exam && !journal.examOptions.some((exam) => exam.id === record.value.exam),
)
const error = ref('')
const nameInput = ref(null)
const saving = ref(false)
let active = true

onMounted(() => nameInput.value?.focus())
onBeforeUnmount(() => (active = false))

/**
 * 1. 이름 재입력 시 기존 유효성 오류 해제
 */
function onInput(event) {
  if (event.target.name === 'name') event.target.setCustomValidity('')
}

/**
 * 1. 수련 이름과 메모 길이를 확인하고 과목 연결
 * 2. 서버 기록은 변경된 메모만 포함해 저장, 기존 기기 기록은 로컬 처리
 * 3. 저장 실패 시 오류 안내 후 잠금 해제
 */
async function submit() {
  if (saving.value) return
  const current = record.value
  if (!current) {
    error.value = '수련 기록을 찾을 수 없어요.'
    return
  }
  if (!form.name.trim()) {
    nameInput.value.setCustomValidity('수련 이름을 적어 주세요.')
    nameInput.value.reportValidity()
    return
  }
  if ([...form.note].length > 2000) {
    error.value = '메모는 2,000자까지 적을 수 있어요.'
    return
  }
  const draft = { ...form }
  saving.value = true
  error.value = ''
  try {
    const linked = await subjects.link(draft.subject)
    if (!active || record.value !== current) return
    if (current.sessionId) {
      await editRecord(current.sessionId, {
        ...(draft.note !== (current.note ?? '') && { note: draft.note }),
        title: draft.name.trim(),
        subjectId: linked.subjectId,
        examId: draft.exam || null,
      })
      if (!active) return
      if (props.index >= 0)
        journal.updateRecord(props.index, { ...draft, ...linked, tag: current.tag })
      emit('saved')
      return
    }
    const result = journal.updateRecord(props.index, { ...draft, ...linked, tag: current.tag })
    if (!result.ok) {
      error.value = result.error
      return
    }
    emit('saved')
  } catch (cause) {
    error.value = errorMessage(cause, '수련 기록을 저장하지 못했어요.')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <form
    id="record-edit-form"
    class="panel-form"
    :data-record="index"
    @submit.prevent.stop="submit"
    @input="onInput"
  >
    <label class="schedule-field"
      >수련 이름<input
        ref="nameInput"
        v-model="form.name"
        name="name"
        :maxlength="SESSION_TITLE_MAX"
        required
    /></label>
    <SubjectField v-model="form.subject" :disabled="saving" />
    <label class="schedule-field"
      >준비한 시험 (선택)<select v-model="form.exam" name="exam">
        <option value="">선택 안 함</option>
        <option v-for="exam in journal.examOptions" :key="exam.id" :value="exam.id">
          {{ exam.name }}
        </option>
        <option v-if="legacyExam" :value="record.exam">
          {{ record.examName ?? '이전에 연결한 시험' }}
        </option>
      </select></label
    >
    <label v-if="record.sessionId" class="schedule-field">
      수련 메모 (선택)
      <textarea v-model="form.note" name="note" rows="3" :disabled="saving" />
      <small>{{ [...form.note].length }} / 2,000자</small>
    </label>
    <p class="hint" role="status" :hidden="!error">{{ error }}</p>
    <div class="schedule-actions">
      <button class="quiet-button" type="button" data-record-back @click="emit('cancel')">
        취소
      </button>
      <button class="primary" type="submit" :disabled="saving">저장</button>
    </div>
  </form>
</template>
