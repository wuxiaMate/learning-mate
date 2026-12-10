<script setup>
import { onBeforeUnmount, onMounted, ref, useId } from 'vue'
import { errorMessage } from '@/api/errors'
import { SUBJECT_NAME_MAX } from '@/lib/inputLimits'
import { SUBJECT_COLORS } from '@/lib/subjectColors'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { useSubjectStore } from '@/stores/subjects'

const props = defineProps({ initialName: { type: String, required: true } })
const emit = defineEmits(['cancel', 'registered'])
const subjects = useSubjectStore()
const titleId = useId()
const dialog = ref(null)
const name = ref(props.initialName)
const colorKey = ref('PINE')
const saving = ref(false)
const error = ref('')
let active = true

onMounted(() => dialog.value.showModal())
onBeforeUnmount(() => (active = false))

function cancel() {
  if (!saving.value) emit('cancel')
}

async function register() {
  if (saving.value) return
  const subjectName = name.value.trim()
  if (
    !subjectName ||
    Array.from(subjectName).length > SUBJECT_NAME_MAX ||
    subjectName === FREE_TRAINING
  ) {
    error.value = '과목 이름을 확인해 주세요. 1~40자로 입력할 수 있어요.'
    return
  }
  saving.value = true
  error.value = ''
  try {
    const saved = await subjects.add({ name: subjectName, colorKey: colorKey.value })
    if (active) emit('registered', saved)
  } catch (cause) {
    if (active) error.value = errorMessage(cause, '과목을 등록하지 못했어요.')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <Teleport to="body">
    <dialog
      ref="dialog"
      class="panel subject-register-dialog"
      :aria-labelledby="titleId"
      @cancel.prevent="cancel"
    >
      <div class="panel-fabric" aria-hidden="true"></div>
      <header class="panel-heading">
        <h2 :id="titleId">과목 등록</h2>
      </header>
      <div class="panel-content">
        <form class="panel-form" :aria-busy="saving" @submit.prevent="register">
          <label class="schedule-field">
            과목 이름
            <input
              v-model="name"
              :maxlength="SUBJECT_NAME_MAX * 2"
              :disabled="saving"
              required
              autofocus
              @input="error = ''"
            />
          </label>
          <label class="schedule-field">
            표시 색상
            <select v-model="colorKey" :disabled="saving">
              <option v-for="(color, key) in SUBJECT_COLORS" :key="key" :value="key">
                {{ color.label }}
              </option>
            </select>
          </label>
          <p v-if="error" class="hint" role="alert">{{ error }}</p>
          <div class="schedule-actions">
            <button class="quiet-button" type="button" :disabled="saving" @click="cancel">
              취소
            </button>
            <button class="primary" type="submit" :disabled="saving">
              {{ saving ? '등록 중…' : '등록' }}
            </button>
          </div>
        </form>
      </div>
    </dialog>
  </Teleport>
</template>

<style scoped>
.subject-register-dialog {
  width: min(400px, calc(100vw - 32px));
}
.subject-register-dialog::backdrop {
  background: rgb(28 21 15 / 36%);
}
</style>
