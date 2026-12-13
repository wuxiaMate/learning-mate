# RecordEditForm.vue · 선언부-주석

[원본](../../../frontend/src/components/panels/RecordEditForm.vue) · [작업 기록](../README.md)

RecordEditForm.vue의 검증 또는 표시 흐름을 선언부에서 설명한다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
// 수정 · RecordEditForm.vue의 검증 또는 표시 흐름을 선언부에서 설명한다
<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { editRecord } from '@/api/records'
import SubjectField from '@/components/panels/SubjectField.vue'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { SESSION_TITLE_MAX } from '@/lib/inputLimits'
// … 기존 구현 생략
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
<!-- … 기존 구현 생략 -->
<template>
```
