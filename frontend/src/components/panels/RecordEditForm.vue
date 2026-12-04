<script setup>
// 수련 기록 정리: 이름·과목·태그·준비한 시험을 고쳐요.
import { computed, onMounted, reactive, ref } from 'vue'
import { useJournalStore } from '@/stores/journal'
import { SESSION_TITLE_MAX, SUBJECT_NAME_MAX } from '@/lib/inputLimits'

const props = defineProps({
  index: { type: Number, required: true },
})
const emit = defineEmits(['cancel', 'saved'])
const journal = useJournalStore()

const record = computed(() => journal.records[props.index])
const form = reactive({
  name: record.value?.name ?? '',
  subject: record.value?.subject ?? '',
  tag: record.value?.tag ?? '',
  exam: record.value?.exam ?? '',
})
const legacyExam = computed(
  () => record.value?.exam && !journal.exams.some((exam) => exam.id === record.value.exam),
)
const error = ref('')
const nameInput = ref(null)

onMounted(() => nameInput.value?.focus())

function onInput(event) {
  if (event.target.name === 'name') event.target.setCustomValidity('')
}

function submit() {
  const result = journal.updateRecord(props.index, form)
  if (result.nameError) {
    nameInput.value.setCustomValidity(result.nameError)
    nameInput.value.reportValidity()
    return
  }
  if (!result.ok) {
    error.value = result.error
    return
  }
  emit('saved')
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
    <div class="side-form-line two">
      <label class="schedule-field"
        >과목<input
          v-model="form.subject"
          name="subject"
          list="record-edit-subjects"
          :maxlength="SUBJECT_NAME_MAX"
          placeholder="선택하거나 새로 입력"
      /></label>
      <label class="schedule-field"
        >태그 (선택)<input
          v-model="form.tag"
          name="tag"
          list="record-edit-tags"
          maxlength="30"
          placeholder="예) 기출 풀이, 오답 정리"
      /></label>
    </div>
    <datalist id="record-edit-subjects">
      <option v-for="item in journal.groups.subject" :key="item.name" :value="item.name">
        {{ item.name }}
      </option></datalist
    ><datalist id="record-edit-tags">
      <option v-for="item in journal.groups.tag" :key="item.name" :value="item.name">
        {{ item.name }}
      </option>
    </datalist>
    <label class="schedule-field"
      >준비한 시험 (선택)<select v-model="form.exam" name="exam">
        <option value="">선택 안 함</option>
        <option v-for="exam in journal.exams" :key="exam.id" :value="exam.id">
          {{ exam.name }}
        </option>
        <option v-if="legacyExam" :value="record.exam">이전에 연결한 시험</option>
      </select></label
    >
    <p class="hint" role="status" :hidden="!error">{{ error }}</p>
    <div class="schedule-actions">
      <button class="quiet-button" type="button" data-record-back @click="emit('cancel')">
        취소
      </button>
      <button class="primary" type="submit">저장</button>
    </div>
  </form>
</template>
