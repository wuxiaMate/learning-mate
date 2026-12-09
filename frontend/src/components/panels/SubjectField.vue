<script setup>
import { useId } from 'vue'
import { SUBJECT_NAME_MAX } from '@/lib/inputLimits'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { useSubjectStore } from '@/stores/subjects'

const value = defineModel({ type: String, required: true })
defineProps({ required: Boolean, disabled: Boolean, allowFreeTraining: Boolean })
const subjects = useSubjectStore()
const listId = useId()
const namePattern = String.raw`\s*(?:\S(?:.{0,${SUBJECT_NAME_MAX - 2}}\S)?)?\s*`
</script>

<template>
  <label class="schedule-field">
    과목
    <input
      v-model="value"
      name="subject"
      :list="listId"
      :maxlength="SUBJECT_NAME_MAX * 2"
      :pattern="namePattern"
      :title="`과목 이름은 ${SUBJECT_NAME_MAX}자까지 입력할 수 있어요.`"
      :required="required"
      :disabled="disabled"
      placeholder="고르거나 새로 입력"
    />
    <datalist :id="listId">
      <option v-if="allowFreeTraining" :value="FREE_TRAINING"></option>
      <option v-for="subject in subjects.items" :key="subject.id" :value="subject.name"></option>
    </datalist>
  </label>
</template>
