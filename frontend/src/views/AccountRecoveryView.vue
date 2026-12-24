<script setup>
/**
 * 계정 복구 — 탈퇴 신청 후 30일 이내 같은 소셜 계정으로 로그인했을 때 /account/recovery
 * - 진입 시 서버 세션의 복구 대기 정보로 옛 무호·복구 기한 조회 (새로고침해도 유지)
 * - [복구하고 입장]: 탈퇴 신청 취소 → 기록·내공·무호 그대로 연무장
 * - [새로 시작]: 한 번 더 확인 → 옛 계정과 모든 기록을 지우고 약관 동의부터 새로 가입
 */
import { computed, nextTick, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import GateLayout from '@/components/gate/GateLayout.vue'
import { getRecovery, restartAccount, restoreAccount } from '@/api/auth'
import { errorMessage } from '@/api/errors'
import { useSignupStore } from '@/stores/signup'

const router = useRouter()
const signupStore = useSignupStore()

const phase = ref('loading') // loading | ready | confirm | failed
const info = ref(null) // { nickname, recoverableUntil }
const busy = ref(false)
const error = ref('')
const confirmButton = ref(null)

const deadline = computed(() =>
  info.value
    ? new Date(info.value.recoverableUntil).toLocaleDateString('ko-KR', {
        timeZone: 'Asia/Seoul',
        year: 'numeric',
        month: 'long',
        day: 'numeric',
      })
    : '',
)

/** 복구 화면 정보 조회, 복구 대기 정보가 없거나 기한이 지났으면 실패 안내 */
onMounted(async () => {
  try {
    info.value = await getRecovery()
    phase.value = 'ready'
  } catch (e) {
    phase.value = 'failed'
    error.value = errorMessage(e)
  }
})

/**
 * [복구하고 입장]
 * 1. 탈퇴 신청 취소 요청 (서버가 로그인 세션 발급)
 * 2. 성공하면 연무장으로, 실패하면 안내
 */
async function restore() {
  if (busy.value) return
  error.value = ''
  busy.value = true
  try {
    await restoreAccount()
    await router.replace({ name: 'yard' })
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}

/** [새로 시작]: 되돌릴 수 없어서 확인 단계를 한 번 더 보여 주고 확인 버튼에 초점 */
async function askRestart() {
  error.value = ''
  phase.value = 'confirm'
  await nextTick()
  confirmButton.value?.focus()
}

/**
 * [지우고 새로 시작]
 * 1. 옛 계정 영구 삭제 요청 (서버가 같은 소셜 프로필로 가입 대기 시작)
 * 2. 추천 무호를 가입 단계 값에 넣고 약관 동의(1단계)로 이동
 */
async function restart() {
  if (busy.value) return
  error.value = ''
  busy.value = true
  try {
    const result = await restartAccount()
    signupStore.$reset()
    signupStore.suggestedNickname = result.suggestedNickname ?? ''
    await router.replace({ name: 'signup-terms' })
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <GateLayout title="다시 화산으로">
    <p v-if="phase === 'loading'" class="intro" role="status">계정 정보를 확인하고 있어요.</p>

    <template v-else-if="phase === 'ready' || phase === 'confirm'">
      <p class="intro">
        <strong>{{ info.nickname }}</strong> 님은 탈퇴를 신청한 상태예요.
        <strong>{{ deadline }}</strong
        >까지 계정을 되살릴 수 있어요.
      </p>

      <div v-if="phase === 'ready'" class="recovery-actions">
        <p class="note">되살리면 수련 기록·내공·무호가 그대로 돌아와요.</p>
        <button class="primary" type="button" :disabled="busy" @click="restore">
          {{ busy ? '되살리는 중…' : '복구하고 입장' }}
        </button>
        <button type="button" :disabled="busy" @click="askRestart">새로 시작</button>
      </div>

      <div v-else class="recovery-actions confirm" role="group" aria-labelledby="restart-warning">
        <p id="restart-warning" class="warning">
          옛 계정({{ info.nickname }})의 수련 기록·내공·무호가 바로 지워지고 되돌릴 수 없어요. 약관
          동의부터 새로 가입해요.
        </p>
        <button ref="confirmButton" class="danger" type="button" :disabled="busy" @click="restart">
          {{ busy ? '지우는 중…' : '지우고 새로 시작' }}
        </button>
        <button type="button" :disabled="busy" @click="phase = 'ready'">취소</button>
      </div>
    </template>

    <p v-else class="intro">계정 복구를 이어 갈 수 없어요.</p>

    <p v-if="error" class="feedback error" role="alert">{{ error }}</p>
    <RouterLink v-if="phase !== 'loading'" class="gate-link" :to="{ name: 'login' }">
      로그인 화면으로
    </RouterLink>
  </GateLayout>
</template>
