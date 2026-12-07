<script setup>
/**
 * 문파 정하기 — 가입 3단계 /signup/sect
 * - 지금은 화산파만 고를 수 있고, 다른 문파는 잠금으로 표시 (선택 불가)
 * - [가입하고 입장]: 2단계에서 정한 무호 + 문파로 계정 생성 후 연무장
 *   - 서버가 설정·성장(내공 0, 삼류)·하루 목표(120분)를 함께 만듦
 * - 무호가 없으면(새로고침 등) 2단계로 되돌림
 * - 가입 중 무호가 겹치면 2단계로, 약관 동의가 없거나 약관이 바뀌면 1단계로 사유와 함께 이동
 */
import { onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import GateLayout from '@/components/gate/GateLayout.vue'
import { signup } from '@/api/auth'
import { errorCode, errorMessage } from '@/api/errors'
import { useSignupStore } from '@/stores/signup'

const SECTS = [
  {
    code: 'HWASAN',
    name: '화산파',
    hanja: '華山派',
    description: '매화검법으로 이름난 문파. 지금 입문할 수 있어요.',
    open: true,
  },
  {
    code: 'MUDANG',
    name: '무당파',
    hanja: '武當派',
    description: '태극의 이치를 닦는 문파. 아직 산문이 닫혀 있어요.',
    open: false,
  },
  {
    code: 'AMI',
    name: '아미파',
    hanja: '峨嵋派',
    description: '아미산의 고요한 수련 문파. 아직 산문이 닫혀 있어요.',
    open: false,
  },
]

const SEND_BACK = {
  NICKNAME_TAKEN: { name: 'signup-profile', reason: 'nickname-taken' },
  TERMS_AGREEMENT_REQUIRED: { name: 'signup-terms', reason: 'terms-required' },
  TERMS_VERSION_OUTDATED: { name: 'signup-terms', reason: 'terms-changed' },
}

const router = useRouter()
const signupStore = useSignupStore()

const sect = ref('HWASAN')
const busy = ref(false)
const error = ref('')

/** 무호 없이 들어오면(새로고침·주소 직접 입력) 무호 단계로 */
onMounted(() => {
  if (!signupStore.nickname) router.replace({ name: 'signup-profile' })
})

/**
 * [가입하고 입장]
 * 1. 무호·문파로 가입 요청 → 성공하면 가입 단계 값 비우고 연무장으로
 * 2. 무호 중복·약관 문제면 해당 단계로 사유와 함께 이동
 * 3. 그 밖의 오류는 이 화면에 안내 (가입 대기 만료 등)
 */
async function submit() {
  if (busy.value) return
  error.value = ''
  busy.value = true
  try {
    await signup(signupStore.nickname, sect.value)
    signupStore.$reset()
    await router.replace({ name: 'yard' })
  } catch (e) {
    const back = SEND_BACK[errorCode(e)]
    if (back) {
      await router.replace({ name: back.name, query: { reason: back.reason } })
      return
    }
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <GateLayout title="문파를 정하다">
    <p class="signup-step">가입 3 / 3 · 문파 정하기</p>
    <p class="intro">
      <strong>{{ signupStore.nickname }}</strong> 님이 입문할 문파를 골라 주세요.
      <RouterLink class="inline-link" :to="{ name: 'signup-profile' }">무호 바꾸기</RouterLink>
    </p>
    <form class="sect-form" @submit.prevent="submit">
      <fieldset class="sect-options">
        <legend class="sr-only">문파</legend>
        <label
          v-for="item in SECTS"
          :key="item.code"
          class="sect-option"
          :class="{ locked: !item.open, selected: sect === item.code }"
        >
          <input
            v-model="sect"
            type="radio"
            name="sect"
            :value="item.code"
            :disabled="!item.open"
            :aria-describedby="`sect-desc-${item.code}`"
          />
          <span class="sect-seal" aria-hidden="true">{{ item.hanja[0] }}</span>
          <span class="sect-text">
            <strong>{{ item.name }}</strong>
            <small>{{ item.hanja }}</small>
            <span :id="`sect-desc-${item.code}`">{{ item.description }}</span>
          </span>
          <span v-if="!item.open" class="sect-lock">
            <svg viewBox="0 0 16 16" width="14" height="14" aria-hidden="true">
              <path
                d="M4.5 7V5a3.5 3.5 0 0 1 7 0v2h.5a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1h.5Zm1.5 0h4V5a2 2 0 1 0-4 0v2Z"
                fill="currentColor"
              />
            </svg>
            잠김
          </span>
        </label>
      </fieldset>
      <button class="submit" type="submit" :disabled="busy">
        {{ busy ? '가입하는 중…' : '가입하고 입장' }}
      </button>
    </form>
    <p v-if="error" class="feedback error" role="alert">{{ error }}</p>
    <RouterLink class="gate-link" :to="{ name: 'login' }">로그인 화면으로</RouterLink>
  </GateLayout>
</template>
