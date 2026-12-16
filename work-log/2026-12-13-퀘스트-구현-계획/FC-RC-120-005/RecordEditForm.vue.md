# RecordEditForm.vue · FC-RC-120-005

[원본](../../../frontend/src/components/panels/RecordEditForm.vue) · [작업 기록](../README.md)

서버 회차만 메모 입력과 글자 수를 표시하고 바뀐 메모만 전송한다. 수련록 메모 작성·변경·삭제 지원에 사용한다.

## 핵심 구현

```vue
<script setup>
// 수정 · 서버 회차만 메모 입력과 글자 수를 표시하고 바뀐 메모만 전송한다
// 저장된 수련 이름·과목·시험·메모를 수정해요.
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { editRecord } from '@/api/records'
import SubjectField from '@/components/panels/SubjectField.vue'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { SESSION_TITLE_MAX } from '@/lib/inputLimits'
// … 기존 구현 생략
const subjects = useSubjectStore()

const record = computed(() => props.record ?? journal.records[props.index])
const form = reactive({
  note: record.value?.note ?? '',
  name: record.value?.name ?? '',
  subject: record.value?.subject ?? '',
  exam: record.value?.exam ?? '',
})
const legacyExam = computed(
// … 기존 구현 생략
async function submit() {
  if (saving.value) return
  const current = record.value
// … 기존 구현 생략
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
<!-- … 기존 구현 생략 -->
<template>
<!-- … 기존 구현 생략 -->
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
```
