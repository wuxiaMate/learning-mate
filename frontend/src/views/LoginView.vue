<script setup>
// 화산 정문 — 소셜 계정으로 로그인해요. /login
import { computed, defineAsyncComponent, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import GateLayout from '@/components/gate/GateLayout.vue'
import { getAuthorizeUrl } from '@/api/auth'
import { errorMessage } from '@/api/errors'
import { redirectTo } from '@/lib/navigation'

const PROVIDERS = [
  { id: 'google', label: 'Google로 계속하기' },
  { id: 'kakao', label: '카카오로 계속하기' },
  { id: 'naver', label: '네이버로 계속하기' },
]

// 브라우저에 저장한 제공자 ID는 다음 로그인 때 그 버튼에 먼저 초점을 두는 데 써요.
const RECENT_KEY = 'lm:lastProvider'

// 콜백 화면이나 라우터 가드가 로그인 화면으로 돌려보낼 때 넘긴 사유를 안내 문구로 바꿔요.
const loginMessages = new Map([
  ['oauth-cancelled', '소셜 로그인을 취소했어요.'],
  ['oauth-failed', '소셜 로그인에 실패했어요. 다시 시도해 주세요.'],
  ['login-required', '로그인이 필요해요.'],
  ['session-check-failed', '로그인 상태를 확인하지 못했어요. 다시 시도해 주세요.'],
  [
    'withdrawn',
    '탈퇴 신청이 완료됐어요. 30일 이내 같은 소셜 계정으로 다시 연결하면 복구할 수 있어요.',
  ],
  ['logged-out', '로그아웃했어요.'],
])

// 공개용 빌드에서는 테스트 계정 입장을 불러오지 않아요. 팀 전용 배포에서만 VITE_TEST_LOGIN을 켜요.
const DevLogin =
  import.meta.env.DEV || import.meta.env.VITE_TEST_LOGIN === 'true'
    ? defineAsyncComponent(() => import('@/components/gate/DevLogin.vue'))
    : null
const devAdminNickname = import.meta.env.VITE_DEV_ADMIN_NICKNAME

const route = useRoute()
const reason = route.query.reason
const loadingProvider = ref(null)
const recentProvider = ref(null)
const completed = reason === 'logged-out' || reason === 'withdrawn'
const error = ref(completed ? '' : (loginMessages.get(reason) ?? ''))
const notice = ref(completed ? loginMessages.get(reason) : '')
const buttons = ref([])

const feedback = computed(() => {
  if (error.value) return error.value
  if (loadingProvider.value) {
    const provider = PROVIDERS.find((item) => item.id === loadingProvider.value)
    return provider.label.replace('로 계속하기', '') + ' 로그인 화면으로 이동하고 있어요.'
  }
  return notice.value || '처음 로그인하면 약관에 동의하고 무호와 직업을 정한 뒤 수련을 시작해요.'
})

function onPageShow(event) {
  // 뒤로가기로 로그인 화면이 캐시에서 복원되면 이전 로딩 상태를 풀어 버튼을 다시 사용할 수 있게 해요.
  if (event.persisted) loadingProvider.value = null
}

/**
 * 정문 진입 시 최근 사용 제공자 표시
 * 1. 브라우저 저장소에서 마지막으로 쓴 제공자 읽기 (저장소가 막혀 있으면 없음으로)
 * 2. 아는 제공자면 그 버튼에 '최근 사용' 표시
 * 3. 최근 사용 버튼(없으면 첫 버튼)에 초점
 */
onMounted(() => {
  window.addEventListener('pageshow', onPageShow)
  let recent = null
  try {
    recent = localStorage.getItem(RECENT_KEY)
  } catch {
    recent = null
  }
  const index = PROVIDERS.findIndex((provider) => provider.id === recent)
  recentProvider.value = index >= 0 ? recent : null
  buttons.value[Math.max(index, 0)]?.focus({ preventScroll: true })
})
onBeforeUnmount(() => window.removeEventListener('pageshow', onPageShow))

// 소셜 로그인 버튼에서 받은 제공자 ID로 로그인 흐름을 시작해요.
async function login(provider) {
  if (loadingProvider.value) return
  error.value = ''
  notice.value = ''
  loadingProvider.value = provider
  try {
    // 백엔드에서 인가 URL을 받고, 브라우저를 제공자의 로그인 화면으로 이동시켜요.
    const url = await getAuthorizeUrl(provider)
    try {
      localStorage.setItem(RECENT_KEY, provider)
    } catch {
      // 저장소가 막혀 있어도 로그인은 이어가요.
    }
    redirectTo(url)
  } catch (e) {
    error.value = errorMessage(e)
    loadingProvider.value = null
  }
}
</script>

<template>
  <GateLayout title="화산열공" poster>
    <div class="providers">
      <button
        v-for="provider in PROVIDERS"
        :key="provider.id"
        ref="buttons"
        type="button"
        :data-provider="provider.id"
        :disabled="loadingProvider !== null"
        @click="login(provider.id)"
      >
        <span v-if="recentProvider === provider.id" class="recent-badge">최근 사용</span>
        <span v-if="provider.id === 'google'" class="provider-icon google" aria-hidden="true"
          >G</span
        >
        <span v-else-if="provider.id === 'kakao'" class="provider-icon kakao" aria-hidden="true"
          ><span class="bubble"></span
        ></span>
        <span v-else class="provider-icon naver" aria-hidden="true">N</span>
        <span>{{ loadingProvider === provider.id ? '이동하는 중…' : provider.label }}</span>
      </button>
    </div>
    <p class="feedback" :class="{ error: Boolean(error) }" :role="error ? 'alert' : 'status'">
      {{ feedback }}
    </p>
    <component :is="DevLogin" v-if="DevLogin" :admin-nickname="devAdminNickname" />
  </GateLayout>
</template>
