# 검색 중 과목 등록

[원본 frontend/src/components/panels/SubjectField.vue](../../../frontend/src/components/panels/SubjectField.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

WebKit에서 등록과 재시도 버튼의 클릭이 처리되기 전에 검색창을 닫는 초점 이동을 막는다.

## 핵심 코드

```vue
<!-- 수정 · 검색 중 과목 등록 -->
<script setup>
import { computed, nextTick, ref, useId, watch } from 'vue'
import { errorMessage } from '@/api/errors'
import { getSubjects } from '@/api/subjects'
import { SUBJECT_NAME_MAX } from '@/lib/inputLimits'
import { SUBJECT_COLORS } from '@/lib/subjectColors'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { useSubjectStore } from '@/stores/subjects'
import SubjectRegisterDialog from './SubjectRegisterDialog.vue'

const value = defineModel({ type: String, required: true })
const props = defineProps({ required: Boolean, disabled: Boolean, allowFreeTraining: Boolean })
// ... 기존 구현 생략
function onFocusOut(event) {
  if (!event.currentTarget.contains(event.relatedTarget)) closePicker()
}
// ... 기존 구현 생략
function startRegistration() {
  if (!canRegister.value) return
  registrationName.value = term.value
  closePicker()
}
// ... 기존 구현 생략
</script>

<template>
  <div class="schedule-field subject-picker" @focusout="onFocusOut">
    <label :for="inputId">과목</label>
<!-- ... 기존 구현 생략 -->
        <p class="hint" role="alert">{{ error }}</p>
        <button class="quiet-button" type="button" @mousedown.prevent @click="retrySearch">
          다시 찾기
        </button>
      </template>
      <p v-else-if="!options.length" class="hint" role="status">
        {{ term ? '검색 결과가 없어요.' : '등록한 과목이 없어요.' }}
      </p>
      <button
        v-if="canRegister"
        class="quiet-button subject-picker-add"
        type="button"
        @mousedown.prevent
        @click="startRegistration"
      >
        + 과목 등록
      </button>
    </div>
    <SubjectRegisterDialog
      v-if="registrationName"
      :initial-name="registrationName"
      @cancel="afterRegistration()"
      @registered="afterRegistration"
    />
  </div>
</template>
```
