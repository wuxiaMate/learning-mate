<script setup>
/**
 * 무호 정하기 — 가입 2단계 /signup/profile
 * - 입력을 멈추면(0.4초) 서버에 무호 사용 가능 여부를 물어 '쓸 수 있어요' / '이미 쓰는 무호예요' 표시
 * - [다음]: 쓸 수 있는 무호면 기억해 두고 3단계(문파)로, 계정은 3단계에서 생성
 * - 3단계에서 무호가 겹쳐 돌아오면(reason=nickname-taken) 안내
 */
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import GateLayout from '@/components/gate/GateLayout.vue'
import { checkNickname } from '@/api/auth'
import { errorCode, errorMessage, messageFor } from '@/api/errors'
import { NICKNAME_MAX, NICKNAME_MIN } from '@/lib/inputLimits'
import { useSignupStore } from '@/stores/signup'

const CHECK_DELAY_MS = 400

const CHECK_MESSAGES = {
  checking: '확인하는 중…',
  available: '쓸 수 있어요',
  taken: '이미 쓰는 무호예요',
}

const route = useRoute()
const router = useRouter()
const signupStore = useSignupStore()

const nickname = ref(signupStore.nickname || signupStore.suggestedNickname)
const nicknameInput = ref(null)
const busy = ref(false)
const error = ref(route.query.reason === 'nickname-taken' ? messageFor('NICKNAME_TAKEN') : '')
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
 * 4. 가입 대기 세션 만료는 안내, 그 밖의 실패는 표시만 지움 ([다음]에서 다시 확인)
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
 * [다음]: 3단계(문파)로 이동
 * 1. 길이가 맞지 않으면 요청 없이 안내
 * 2. 아직 확인 결과가 없으면(입력 직후 등) 바로 확인 요청
 * 3. 이미 쓰는 무호면 안내하고 멈춤
 * 4. 쓸 수 있으면 무호를 기억해 두고 문파 정하기로 이동
 */
async function next() {
  if (busy.value) return
  error.value = ''

  const value = validNickname(nickname.value)
  if (!value) {
    error.value = '무호를 2~12자로 입력해 주세요.'
    return
  }

  busy.value = true
  try {
    if (check.value !== 'available' && check.value !== 'taken') {
      clearTimeout(checkTimer)
      const { available } = await checkNickname(value)
      check.value = available ? 'available' : 'taken'
    }
    if (check.value === 'taken') {
      error.value = messageFor('NICKNAME_TAKEN')
      return
    }
    signupStore.nickname = value
    await router.push({ name: 'signup-sect' })
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <GateLayout title="무호를 정하다">
    <p class="signup-step">가입 2 / 3 · 무호 정하기</p>
    <p class="intro">강호에서 불릴 이름을 정해 주세요.</p>
    <form class="signup" @submit.prevent="next">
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
        {{ busy ? '확인하는 중…' : '다음' }}
      </button>
    </form>
    <p v-if="error" class="feedback error" role="alert">{{ error }}</p>
    <RouterLink class="gate-link" :to="{ name: 'login' }">로그인 화면으로</RouterLink>
  </GateLayout>
</template>
