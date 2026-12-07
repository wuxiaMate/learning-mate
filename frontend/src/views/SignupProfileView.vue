<script setup>
// 무호 정하기 — 가입 2단계 /signup/profile
// - 약관 동의를 마친 가입 대기 세션 + 무호로 계정 생성
// - 약관 동의가 없거나 그 사이 약관이 바뀌면 1단계로 되돌림
import { onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import GateLayout from '@/components/gate/GateLayout.vue'
import { signup } from '@/api/auth'
import { errorCode, errorMessage } from '@/api/errors'
import { NICKNAME_MAX, NICKNAME_MIN } from '@/lib/inputLimits'
import { useSignupStore } from '@/stores/signup'

// 1단계로 돌려보낼 오류 코드 → 1단계 안내 사유
const BACK_TO_TERMS = {
  TERMS_AGREEMENT_REQUIRED: 'terms-required',
  TERMS_VERSION_OUTDATED: 'terms-changed',
}

const router = useRouter()
const signupStore = useSignupStore()

const nickname = ref(signupStore.suggestedNickname)
const nicknameInput = ref(null)
const busy = ref(false)
const error = ref('')

onMounted(() => nicknameInput.value?.focus())

async function submit() {
  if (busy.value) return
  error.value = ''

  // 앞뒤 공백 제거 후 코드 포인트 기준 길이 확인 (백엔드도 같은 검사)
  const value = nickname.value.trim()
  const length = Array.from(value).length
  if (length < NICKNAME_MIN || length > NICKNAME_MAX) {
    error.value = '무호를 2~12자로 입력해 주세요.'
    return
  }

  busy.value = true
  try {
    await signup(value)
    signupStore.$reset()
    await router.replace({ name: 'yard' })
  } catch (e) {
    const reason = BACK_TO_TERMS[errorCode(e)]
    if (reason) {
      await router.replace({ name: 'signup-terms', query: { reason } })
      return
    }
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <GateLayout title="무호를 정하다">
    <p class="signup-step">가입 2 / 2 · 무호 정하기</p>
    <p class="intro">강호에서 불릴 이름을 정하면 바로 수련장으로 들어가요.</p>
    <form class="signup" @submit.prevent="submit">
      <label for="nickname">무호</label>
      <input
        id="nickname"
        ref="nicknameInput"
        v-model="nickname"
        required
        :maxlength="NICKNAME_MAX"
        autocomplete="nickname"
      />
      <p class="note">2~12자로 정해 주세요.</p>
      <button class="submit" type="submit" :disabled="busy">
        {{ busy ? '가입하는 중…' : '가입하고 입장' }}
      </button>
    </form>
    <p v-if="error" class="feedback error" role="alert">{{ error }}</p>
    <RouterLink class="gate-link" :to="{ name: 'login' }">로그인 화면으로</RouterLink>
  </GateLayout>
</template>
