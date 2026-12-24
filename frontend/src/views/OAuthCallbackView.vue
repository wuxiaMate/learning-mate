<script setup>
// 소셜 로그인 제공자가 돌려보내는 화면
// - 가입된 계정 → 연무장
// - 처음 온 사용자 → 가입 1단계(약관 동의), 계정은 아직 만들지 않음
// - 탈퇴 신청 후 30일 이내 → 계정 복구 화면 (로그인하지 않은 상태)
import { onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import GateLayout from '@/components/gate/GateLayout.vue'
import { completeOAuth } from '@/api/auth'
import { errorMessage } from '@/api/errors'
import { useSignupStore } from '@/stores/signup'

const route = useRoute()
const router = useRouter()

// 콜백 확인 중, 실패 화면 구분
const phase = ref('loading')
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

    if (result.status === 'WITHDRAWN') {
      await router.replace({ name: 'login', query: { reason: 'withdrawn' } })
      return
    }

    // 미가입: 추천 무호를 2단계용으로 보관 후 약관 동의로 이동
    // - replace: 뒤로 가기로 이미 쓴 콜백 주소에 돌아오지 않게 함
    if (result.status === 'SIGNUP_REQUIRED') {
      useSignupStore().suggestedNickname = result.suggestedNickname ?? ''
      await router.replace({ name: 'signup-terms' })
      return
    }

    if (result.status === 'RECOVERY_AVAILABLE') {
      await router.replace({ name: 'account-recovery' })
      return
    }

    // 로그인 완료 응답을 받으면 연무장으로 들어가요.
    await router.replace({ name: 'yard' })
  } catch (e) {
    phase.value = 'failed'
    error.value = errorMessage(e)
  }
})
</script>

<template>
  <GateLayout>
    <p v-if="phase === 'loading'" class="intro" role="status">로그인을 확인하고 있어요.</p>
    <p v-else class="intro">소셜 로그인을 마치지 못했어요.</p>

    <p v-if="error" class="feedback error" role="alert">{{ error }}</p>
    <RouterLink v-if="phase !== 'loading'" class="gate-link" :to="{ name: 'login' }">
      로그인 화면으로
    </RouterLink>
  </GateLayout>
</template>
