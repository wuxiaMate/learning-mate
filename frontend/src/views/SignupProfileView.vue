<script setup>
/**
 * 무호 정하기 — 가입 2단계 /signup/profile
 * - 입력을 멈추면(0.4초) 서버에 무호 사용 가능 여부를 물어 '쓸 수 있어요' / '이미 쓰는 무호예요' 표시
 * - 가입 버튼: 약관 동의를 마친 가입 대기 세션 + 무호로 계정 생성 후 연무장
 * - 확인 결과와 상관없이 최종 판단은 가입 요청의 409 NICKNAME_TAKEN
 * - 약관 동의가 없거나 그 사이 약관이 바뀌면 1단계로 되돌림
 */
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import GateLayout from '@/components/gate/GateLayout.vue'
import { checkNickname, signup } from '@/api/auth'
import { errorCode, errorMessage } from '@/api/errors'
import { NICKNAME_MAX, NICKNAME_MIN } from '@/lib/inputLimits'
import { useSignupStore } from '@/stores/signup'

const CHECK_DELAY_MS = 400

const BACK_TO_TERMS = {
  TERMS_AGREEMENT_REQUIRED: 'terms-required',
  TERMS_VERSION_OUTDATED: 'terms-changed',
}

const CHECK_MESSAGES = {
  checking: '확인하는 중…',
  available: '쓸 수 있어요',
  taken: '이미 쓰는 무호예요',
}

const router = useRouter()
const signupStore = useSignupStore()

const nickname = ref(signupStore.suggestedNickname)
const nicknameInput = ref(null)
const busy = ref(false)
const error = ref('')
const check = ref('idle')
const checkMessage = computed(() => CHECK_MESSAGES[check.value] ?? '')
let checkTimer = null

/**
 * 앞뒤 공백 제거 후 코드 포인트 기준 길이 검사 (백엔드와 같은 기준, 이모지 1자)
 * - 맞으면 다듬은 값, 아니면 null
 */
function validNickname(raw) {
  const value = raw.trim()
  const length = Array.from(value).length
  return length >= NICKNAME_MIN && length <= NICKNAME_MAX ? value : null
}

/**
 * 입력이 바뀔 때마다 확인 예약 (디바운스)
 * 1. 이전 예약 취소, 표시 초기화
 * 2. 길이가 맞지 않으면 서버에 묻지 않음 (안내는 아래 '2~12자' 문구)
 * 3. 0.4초 동안 더 입력이 없으면 확인 실행
 */
function scheduleCheck(raw) {
  clearTimeout(checkTimer)
  check.value = 'idle'
  const value = validNickname(raw)
  if (!value) return
  checkTimer = setTimeout(() => runCheck(value), CHECK_DELAY_MS)
}

/**
 * 서버에 사용 가능 여부 확인
 * 1. '확인하는 중…' 표시 후 요청
 * 2. 응답이 왔을 때 입력값이 이미 바뀌었으면 무시 (늦게 온 응답이 새 결과를 덮지 않게)
 * 3. 결과에 따라 쓸 수 있음 / 이미 씀 표시
 * 4. 가입 대기 세션 만료는 안내, 그 밖의 실패는 표시만 지움 (가입 요청에서 다시 판단)
 */
async function runCheck(value) {
  check.value = 'checking'
  try {
    const { available } = await checkNickname(value)
    if (validNickname(nickname.value) !== value) return
    check.value = available ? 'available' : 'taken'
  } catch (e) {
    if (validNickname(nickname.value) !== value) return
    check.value = 'idle'
    if (errorCode(e) === 'SIGNUP_SESSION_EXPIRED') error.value = errorMessage(e)
  }
}

watch(nickname, scheduleCheck, { immediate: true })

onMounted(() => nicknameInput.value?.focus())
onBeforeUnmount(() => clearTimeout(checkTimer))

/**
 * 가입하고 입장
 * 1. 길이가 맞지 않으면 요청 없이 안내
 * 2. 가입 요청 → 성공하면 추천 무호 비우고 연무장으로
 * 3. 약관 동의 없음·약관 변경이면 1단계로 사유와 함께 이동
 * 4. 무호 중복(409)이면 '이미 쓰는 무호예요' 표시와 오류 안내
 */
async function submit() {
  if (busy.value) return
  error.value = ''

  const value = validNickname(nickname.value)
  if (!value) {
    error.value = '무호를 2~12자로 입력해 주세요.'
    return
  }

  busy.value = true
  try {
    await signup(value)
    signupStore.$reset()
    await router.replace({ name: 'yard' })
  } catch (e) {
    const code = errorCode(e)
    const reason = BACK_TO_TERMS[code]
    if (reason) {
      await router.replace({ name: 'signup-terms', query: { reason } })
      return
    }
    if (code === 'NICKNAME_TAKEN') check.value = 'taken'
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
        aria-describedby="nickname-check nickname-note"
      />
      <p id="nickname-check" class="nickname-check" :class="check" role="status">
        {{ checkMessage }}
      </p>
      <p id="nickname-note" class="note">2~12자로 정해 주세요.</p>
      <button class="submit" type="submit" :disabled="busy">
        {{ busy ? '가입하는 중…' : '가입하고 입장' }}
      </button>
    </form>
    <p v-if="error" class="feedback error" role="alert">{{ error }}</p>
    <RouterLink class="gate-link" :to="{ name: 'login' }">로그인 화면으로</RouterLink>
  </GateLayout>
</template>
