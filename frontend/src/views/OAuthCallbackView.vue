<script setup>
import { onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { completeOAuth, errorMessage, signup } from '@/api/auth'

const route = useRoute()
const router = useRouter()

const phase = ref('loading')
const busy = ref(false)
const nickname = ref('')
const error = ref('')

onMounted(async () => {
  const { provider } = route.params
  const { code, state, error: providerError } = route.query

  if (providerError) {
    const reason = providerError === 'access_denied' ? 'oauth-cancelled' : 'oauth-failed'
    await router.replace({ name: 'login', query: { reason } })
    return
  }

  if (typeof code !== 'string' || !code || typeof state !== 'string' || !state) {
    phase.value = 'failed'
    error.value = '로그인을 처음부터 다시 시도해 주세요.'
    return
  }

  try {
    await router.replace({ name: 'auth-callback', params: { provider } })
    const result = await completeOAuth(provider, code, state)

    if (result.status === 'SIGNUP_REQUIRED') {
      nickname.value = result.suggestedNickname ?? ''
      phase.value = 'signup'
      return
    }

    await router.replace({ name: 'focus-new' })
  } catch (e) {
    phase.value = 'failed'
    error.value = errorMessage(e)
  }
})

async function submitSignup() {
  if (busy.value) return
  error.value = ''

  const value = nickname.value.trim()
  const length = Array.from(value).length
  if (length < 2 || length > 12) {
    error.value = '무호를 2~12자로 입력해 주세요.'
    return
  }

  busy.value = true
  try {
    await signup(value)
    await router.replace({ name: 'focus-new' })
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main class="callback">
    <p v-if="phase === 'loading'" role="status">로그인을 확인하고 있어요.</p>

    <form v-else-if="phase === 'signup'" @submit.prevent="submitSignup">
      <label for="nickname">무호</label>
      <input id="nickname" v-model="nickname" required autocomplete="nickname" />
      <p>무호를 2~12자로 입력해 주세요.</p>
      <p>계속하면 서비스 이용약관에 동의하게 돼요.</p>
      <button type="submit" :disabled="busy">가입하기</button>
    </form>

    <p v-if="error" role="alert">{{ error }}</p>
    <RouterLink v-if="phase !== 'loading'" :to="{ name: 'login' }">로그인 화면으로</RouterLink>
  </main>
</template>

<style scoped>
.callback {
  max-width: 28rem;
  margin: 3rem auto;
  padding: 1.5rem;
}
form {
  display: grid;
  gap: 0.75rem;
  margin-bottom: 1rem;
}
input,
button {
  padding: 0.65rem;
}
</style>
