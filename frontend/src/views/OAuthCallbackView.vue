<script setup>
import { onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { completeOAuth, errorMessage, signup } from '@/api/auth'

const route = useRoute()
const router = useRouter()

// 콜백 확인 중, 가입 화면, 실패 화면을 구분하는 상태예요.
const phase = ref('loading')
const busy = ref(false)
const nickname = ref('')
const error = ref('')

// 제공자가 브라우저를 이 화면으로 돌려보내면 URL에서 제공자와 인가 결과를 읽어요.
onMounted(async () => {
  const { provider } = route.params
  const { code, state, error: providerError } = route.query

  // 제공자가 취소나 오류를 반환하면 사유를 담아 로그인 화면으로 돌아가요.
  if (providerError) {
    const reason = providerError === 'access_denied' ? 'oauth-cancelled' : 'oauth-failed'
    await router.replace({ name: 'login', query: { reason } })
    return
  }

  // code와 state가 각각 단일 문자열이고 값이 들어 있어야 콜백 API를 호출해요.
  if (typeof code !== 'string' || !code || typeof state !== 'string' || !state) {
    phase.value = 'failed'
    error.value = '로그인을 처음부터 다시 시도해 주세요.'
    return
  }

  try {
    // 변수에 담아 둔 code와 state를 백엔드에 넘기기 전에 주소창과 현재 방문 기록에서 쿼리를 지워요.
    await router.replace({ name: 'auth-callback', params: { provider } })
    const result = await completeOAuth(provider, code, state)

    // 미가입이면 추천 무호를 채우고 이 화면에서 가입 폼을 열어요.
    if (result.status === 'SIGNUP_REQUIRED') {
      nickname.value = result.suggestedNickname ?? ''
      phase.value = 'signup'
      return
    }

    // 로그인 완료 응답을 받으면 폐관 준비 화면으로 이동해요.
    await router.replace({ name: 'focus-new' })
  } catch (e) {
    phase.value = 'failed'
    error.value = errorMessage(e)
  }
})

async function submitSignup() {
  if (busy.value) return
  error.value = ''

  // 앞뒤 공백을 없애고 코드 포인트 기준으로 무호 길이를 확인해요. 백엔드도 길이를 검사해요.
  const value = nickname.value.trim()
  const length = Array.from(value).length
  if (length < 2 || length > 12) {
    error.value = '무호를 2~12자로 입력해 주세요.'
    return
  }

  busy.value = true
  try {
    // 무호만 전송해요. 백엔드는 콜백 이후 세션에 보관한 소셜 계정 정보로 가입을 완료해요.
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
