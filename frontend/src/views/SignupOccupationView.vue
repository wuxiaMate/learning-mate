<script setup>
/**
 * 직업 정하기 — 가입 3단계 /signup/occupation, 기존 회원 입력 /account/occupation
 * - 가입: 고른 직업을 기억해 두고 4단계(문파)로, 계정은 4단계에서 생성
 * - 기존 회원(existing): 직업이 없을 때만 라우터가 보내는 화면, 저장 후 연무장으로
 * - 무호 없이 들어오면(새로고침 등) 2단계로 되돌림
 */
import { onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import GateLayout from '@/components/gate/GateLayout.vue'
import { errorMessage } from '@/api/errors'
import { OCCUPATIONS } from '@/lib/occupations'
import { useAuthStore } from '@/stores/auth'
import { useSignupStore } from '@/stores/signup'

const props = defineProps({ existing: Boolean })
const router = useRouter()
const auth = useAuthStore()
const signupStore = useSignupStore()

const occupation = ref(props.existing ? '' : signupStore.occupation)
const busy = ref(false)
const error = ref('')

onMounted(() => {
  if (!props.existing && !signupStore.nickname) router.replace({ name: 'signup-profile' })
})

/**
 * [다음] 또는 [저장하고 입장]
 * 1. 가입 중이면 직업을 기억해 두고 문파 정하기로 이동
 * 2. 기존 회원이면 서버에 저장한 뒤 연무장으로 이동
 */
async function submit() {
  if (busy.value || !occupation.value) return
  error.value = ''
  busy.value = true
  try {
    if (props.existing) {
      await auth.changeOccupation(occupation.value)
      await router.replace({ name: 'yard' })
    } else {
      signupStore.occupation = occupation.value
      await router.push({ name: 'signup-sect' })
    }
  } catch (e) {
    error.value = errorMessage(e, '직업을 저장하지 못했어요. 다시 시도해 주세요.')
  } finally {
    busy.value = false
  }
}

async function leave() {
  if (busy.value) return
  busy.value = true
  try {
    await auth.signOut()
    await router.replace({ name: 'login', query: { reason: 'logged-out' } })
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <GateLayout title="직업을 정하다">
    <p v-if="!existing" class="signup-step">가입 3 / 4 · 직업 정하기</p>
    <p class="intro">
      {{
        existing
          ? '수련을 이어 가기 전에 지금 하는 일을 한 번만 알려 주세요.'
          : '지금 하는 일을 하나 골라 주세요.'
      }}
    </p>
    <form class="occupation-form" @submit.prevent="submit">
      <fieldset class="occupation-options" aria-describedby="occupation-note">
        <legend class="sr-only">직업</legend>
        <label v-for="item in OCCUPATIONS" :key="item.code">
          <input v-model="occupation" type="radio" name="occupation" :value="item.code" required />
          <span>{{ item.label }}</span>
        </label>
      </fieldset>
      <p id="occupation-note" class="note">
        학습 에이전트가 커리큘럼을 짤 때 참고해요. 설정에서 언제든 바꿀 수 있어요.
      </p>
      <button class="submit" type="submit" :disabled="busy || !occupation">
        {{ existing ? (busy ? '저장하는 중…' : '저장하고 입장') : '다음' }}
      </button>
    </form>
    <p v-if="error" class="feedback error" role="alert">{{ error }}</p>
    <button v-if="existing" class="gate-link" type="button" :disabled="busy" @click="leave">
      로그아웃
    </button>
    <RouterLink v-else class="gate-link" :to="{ name: 'signup-profile' }">무호 바꾸기</RouterLink>
  </GateLayout>
</template>
