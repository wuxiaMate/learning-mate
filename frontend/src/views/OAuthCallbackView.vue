<script setup>
// 소셜 로그인 제공자가 돌려보내는 화면이에요. 로그인을 마치거나, 처음이면 무호를 정해 가입해요.
import { nextTick, onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import GateLayout from '@/components/gate/GateLayout.vue'
import { completeOAuth, signup } from '@/api/auth'
import { errorMessage } from '@/api/errors'
import { NICKNAME_MAX, NICKNAME_MIN } from '@/lib/inputLimits'

const route = useRoute()
const router = useRouter()

// 콜백 확인 중, 가입 화면, 실패 화면을 구분하는 상태예요.
const phase = ref('loading')
const busy = ref(false)
const nickname = ref('')
const error = ref('')
const nicknameInput = ref(null)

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
      await nextTick()
      nicknameInput.value?.focus()
      return
    }

    // 로그인 완료 응답을 받으면 연무장으로 들어가요.
    await router.replace({ name: 'yard' })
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
  if (length < NICKNAME_MIN || length > NICKNAME_MAX) {
    error.value = '무호를 2~12자로 입력해 주세요.'
    return
  }

  busy.value = true
  try {
    // 무호만 전송해요. 백엔드는 콜백 이후 세션에 보관한 소셜 계정 정보로 가입을 완료해요.
    await signup(value)
    await router.replace({ name: 'yard' })
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <GateLayout :title="phase === 'signup' ? '무호를 정하다' : '화산에 들다'">
    <p v-if="phase === 'loading'" class="intro" role="status">로그인을 확인하고 있어요.</p>

    <template v-else-if="phase === 'signup'">
      <p class="intro">강호에서 불릴 이름을 정하면 바로 수련장으로 들어가요.</p>
      <form class="signup" @submit.prevent="submitSignup">
        <label for="nickname">무호</label>
        <input
          id="nickname"
          ref="nicknameInput"
          v-model="nickname"
          required
          :maxlength="NICKNAME_MAX"
          autocomplete="nickname"
        />
        <p class="note">2~12자로 정해 주세요. 계속하면 서비스 이용약관에 동의하게 돼요.</p>
        <button class="submit" type="submit" :disabled="busy">
          {{ busy ? '가입하는 중…' : '가입하고 입장' }}
        </button>
      </form>
    </template>

    <p v-else class="intro">소셜 로그인을 마치지 못했어요.</p>

    <p v-if="error" class="feedback error" role="alert">{{ error }}</p>
    <RouterLink v-if="phase !== 'loading'" class="gate-link" :to="{ name: 'login' }">
      로그인 화면으로
    </RouterLink>
  </GateLayout>
</template>
