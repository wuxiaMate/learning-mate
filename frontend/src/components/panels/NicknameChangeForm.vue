<script setup>
import { computed, ref, watch } from 'vue'
import { errorCode, errorMessage, messageFor } from '@/api/errors'
import { checkMyNickname } from '@/api/users'
import { NICKNAME_MAX, NICKNAME_MIN, validNickname } from '@/lib/inputLimits'
import { useAuthStore } from '@/stores/auth'

const CHECK_DELAY_MS = 400
const LENGTH_HINT = `무호를 ${NICKNAME_MIN}~${NICKNAME_MAX}자로 입력해 주세요.`
const CHECK_MESSAGES = {
  checking: '무호를 확인하는 중…',
  available: '쓸 수 있는 무호예요.',
  taken: messageFor('NICKNAME_TAKEN'),
  failed: '중복 확인에 실패했어요. 변경을 누르면 다시 확인해요.',
  unchanged: '지금 쓰는 무호예요.',
  idle: LENGTH_HINT,
}

const auth = useAuthStore()
const draft = ref('')
const check = ref('idle')
const saving = ref(false)
const saveMessage = ref('')
const nickname = computed(() => auth.user?.nickname)
const candidate = computed(() => validNickname(draft.value))
const canSave = computed(
  () =>
    Boolean(candidate.value) &&
    candidate.value !== nickname.value &&
    (check.value === 'available' || check.value === 'failed') &&
    !saving.value,
)
const invalid = computed(
  () => (Boolean(draft.value) && !candidate.value) || check.value === 'taken',
)
const status = computed(() => saveMessage.value || CHECK_MESSAGES[check.value])

watch(
  [candidate, nickname],
  ([value, current], _, onCleanup) => {
    saveMessage.value = ''
    check.value = 'idle'
    if (!value || !current) return
    if (value === current) {
      check.value = 'unchanged'
      return
    }

    check.value = 'checking'
    const controller = new AbortController()
    const timer = setTimeout(async () => {
      try {
        const { available } = await checkMyNickname(value, controller.signal)
        if (!controller.signal.aborted) check.value = available ? 'available' : 'taken'
      } catch {
        if (!controller.signal.aborted) check.value = 'failed'
      }
    }, CHECK_DELAY_MS)

    onCleanup(() => {
      clearTimeout(timer)
      controller.abort()
    })
  },
  { flush: 'sync' },
)

async function submit() {
  if (!canSave.value) return

  saving.value = true
  saveMessage.value = ''
  try {
    await auth.changeNickname(candidate.value)
    draft.value = ''
    saveMessage.value = '무호를 변경했어요.'
  } catch (error) {
    if (errorCode(error) === 'NICKNAME_TAKEN') {
      check.value = 'taken'
    } else {
      saveMessage.value = errorMessage(error)
    }
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <form class="nickname-change-form" @submit.prevent="submit">
    <label class="settings-row">
      <span>새 무호</span>
      <input
        v-model="draft"
        name="nickname"
        type="text"
        autocomplete="nickname"
        aria-describedby="settings-nickname-status"
        :aria-invalid="invalid"
        :disabled="saving"
      />
    </label>
    <div class="settings-save">
      <p id="settings-nickname-status" class="hint" role="status">{{ status }}</p>
      <button class="primary" type="submit" :disabled="!canSave">
        {{ saving ? '변경 중…' : '무호 변경' }}
      </button>
    </div>
  </form>
</template>

<style scoped>
.nickname-change-form {
  display: grid;
  gap: 7px;
}

.settings-row {
  grid-template-columns: minmax(0, 1fr) minmax(0, 2fr);
}

button:disabled {
  opacity: 0.6;
  cursor: default;
}
</style>
