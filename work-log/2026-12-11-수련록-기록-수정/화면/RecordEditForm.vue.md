# RecordEditForm.vue

[RecordEditForm.vue](../../../frontend/src/components/panels/RecordEditForm.vue)

RecordEditForm에서 수련록 기록 수정을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
<script setup>
// 저장된 수련 이름·과목·시험을 수정해요.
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
  name: record.value?.name ?? '',
  subject: record.value?.subject ?? '',
  exam: record.value?.exam ?? '',
})
const legacyExam = computed(
  () => record.value?.exam && !journal.examOptions.some((exam) => exam.id === record.value.exam),
```

```vue
  error.value = ''
  try {
    const linked = await subjects.link(draft.subject)
    if (!active || record.value !== current) return
    if (current.sessionId) {
      await editRecord(current.sessionId, {
        title: draft.name.trim(),
        subjectId: linked.subjectId,
        examId: draft.exam || null,
      })
      if (!active) return
      if (props.index >= 0) journal.updateRecord(props.index, { ...draft, ...linked, tag: current.tag })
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
```

```vue
        name="name"
        :maxlength="SESSION_TITLE_MAX"
        required
    /></label>
    <SubjectField v-model="form.subject" :disabled="saving" />
    <label class="schedule-field"
      >준비한 시험 (선택)<select v-model="form.exam" name="exam">
        <option value="">선택 안 함</option>
        <option v-for="exam in journal.examOptions" :key="exam.id" :value="exam.id">
```
