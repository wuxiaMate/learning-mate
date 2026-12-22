<script setup>
// 입문 서약 — 가입 1단계, 약관 동의 /signup/terms
// - 항목마다 따로 동의 (모두 동의는 한 번에 체크하는 편의 기능)
// - 필수 항목을 모두 체크해야 다음 버튼 활성
// - 결정은 서버 가입 대기 세션에 보관, 계정은 2단계(무호)에서 생성
import { computed, nextTick, onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import GateLayout from '@/components/gate/GateLayout.vue'
import TermsDialog from '@/components/terms/TermsDialog.vue'
import { acceptTerms, pendingTerms, withdrawAccount } from '@/api/users'
import { agreeSignupTerms, logout } from '@/api/auth'
import { getTerms } from '@/api/terms'
import { errorCode, errorMessage } from '@/api/errors'

// 2단계에서 돌려보낸 사유 → 안내 문구
const REASONS = {
  'terms-required': '약관 동의부터 해 주세요.',
  'terms-changed': '약관이 바뀌었어요. 바뀐 내용을 확인하고 다시 동의해 주세요.',
}

const props = defineProps({ renewal: Boolean })
const route = useRoute()
const router = useRouter()

const phase = ref('loading') // loading | ready | failed
const terms = ref([])
const checked = ref({}) // { SERVICE: true, ... }
const busy = ref(false)
const error = ref(REASONS[route.query.reason] ?? '')
const viewing = ref(null)
let opener = null

const allChecked = computed(
  () => terms.value.length > 0 && terms.value.every((item) => checked.value[item.type]),
)
const requiredChecked = computed(() =>
  terms.value.every((item) => !item.required || checked.value[item.type]),
)

// 체크박스 옆 문구
function label(item) {
  return item.type === 'AGE_14' ? '만 14세 이상이에요' : `${item.title}에 동의`
}

async function load() {
  phase.value = 'loading'
  try {
    terms.value = props.renewal ? await pendingTerms() : await getTerms()
    if (props.renewal && !terms.value.length) {
      await router.replace({ name: 'yard' })
      return
    }
    checked.value = Object.fromEntries(terms.value.map((item) => [item.type, false]))
    phase.value = 'ready'
  } catch (e) {
    phase.value = 'failed'
    error.value = errorMessage(e, '약관을 불러오지 못했어요. 다시 시도해 주세요.')
  }
}

onMounted(load)

function retry() {
  error.value = ''
  load()
}

// 모두 동의: 선택 항목 포함 전체 체크·해제
function toggleAll(event) {
  for (const item of terms.value) checked.value[item.type] = event.target.checked
}

function openTerms(item, event) {
  opener = event.currentTarget
  viewing.value = item
}

async function closeTerms() {
  viewing.value = null
  await nextTick()
  opener?.focus()
}

async function submit() {
  if (busy.value || !requiredChecked.value) return
  error.value = ''
  busy.value = true
  try {
    // 화면에 보여 준 버전 그대로 전송 → 서버가 현재 버전과 비교
    const agree = props.renewal ? acceptTerms : agreeSignupTerms
    await agree(
      terms.value.map((item) => ({
        type: item.type,
        version: item.version,
        agreed: Boolean(checked.value[item.type]),
      })),
    )
    if (props.renewal) await router.replace({ name: 'yard' })
    else await router.push({ name: 'signup-profile' })
  } catch (e) {
    // 그 사이 약관 변경 → 새 약관을 다시 불러와 처음부터 동의
    if (errorCode(e) === 'TERMS_VERSION_OUTDATED') await load()
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}

async function leave(withdraw) {
  if (busy.value) return
  if (
    withdraw &&
    !window.confirm(
      '같은 소셜 계정으로 다시 인증하면 연결이 즉시 해제돼요. 탈퇴를 신청할까요? 진행 중인 수련과 방 참여가 종료되고 30일 이내에 같은 계정으로 복구할 수 있어요.',
    )
  )
    return
  busy.value = true
  try {
    if (withdraw) {
      if (await withdrawAccount()) return
    } else await logout()
    await router.replace({ name: 'login', query: { reason: 'logged-out' } })
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <GateLayout :title="renewal ? '필수 약관 재동의' : '입문 서약'">
    <p v-if="!renewal" class="signup-step">가입 1 / 4 · 약관 동의</p>
    <p v-if="renewal" class="intro">계속 이용하려면 아래 필수 약관을 확인하고 동의해 주세요.</p>
    <p v-else class="intro">화산에 들기 전에 아래 내용을 확인하고 동의해 주세요.</p>

    <p v-if="phase === 'loading'" class="feedback" role="status">약관을 불러오고 있어요.</p>

    <form v-else-if="phase === 'ready'" class="terms-form" @submit.prevent="submit">
      <label class="terms-all">
        <input type="checkbox" :checked="allChecked" @change="toggleAll" />
        <span>
          <strong>모두 동의</strong>
          <small v-if="!renewal">선택 항목(마케팅 정보 수신)까지 모두 동의해요.</small>
        </span>
      </label>

      <ul class="terms-items">
        <li v-for="item in terms" :key="item.type">
          <label>
            <input
              v-model="checked[item.type]"
              type="checkbox"
              :name="item.type"
              :aria-describedby="item.summary ? `terms-summary-${item.type}` : undefined"
            />
            <span>
              <em :class="item.required ? 'required' : 'optional'">
                {{ item.required ? '필수' : '선택' }}
              </em>
              {{ label(item) }}
            </span>
          </label>
          <button
            type="button"
            class="terms-view"
            :aria-label="`${item.title} 보기`"
            @click="openTerms(item, $event)"
          >
            보기
          </button>
          <p v-if="item.summary" :id="`terms-summary-${item.type}`" class="terms-summary">
            {{ item.summary }}
          </p>
        </li>
      </ul>

      <p v-if="!renewal" class="terms-note">
        선택 항목에 동의하지 않아도 가입하고 모든 기능을 쓸 수 있어요.
      </p>
      <button class="submit" type="submit" :disabled="!requiredChecked || busy">
        {{ busy ? '확인하는 중…' : '동의하고 계속' }}
      </button>
    </form>

    <p v-if="error" class="feedback error" role="alert">{{ error }}</p>
    <button v-if="phase === 'failed'" type="button" class="terms-retry" @click="retry">
      다시 불러오기
    </button>
    <template v-if="renewal">
      <button class="gate-link" type="button" :disabled="busy" @click="leave(false)">
        로그아웃
      </button>
      <button class="gate-link" type="button" :disabled="busy" @click="leave(true)">
        회원 탈퇴
      </button>
    </template>
    <RouterLink v-else class="gate-link" :to="{ name: 'login' }">로그인 화면으로</RouterLink>

    <TermsDialog
      v-if="viewing"
      :title="viewing.title"
      :version="viewing.version"
      :content="viewing.content"
      @close="closeTerms"
    />
  </GateLayout>
</template>
