import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    // 화산 정문 (소셜 로그인)
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
    },
    {
      // 제공자가 브라우저를 돌려보내는 Vue 경로예요. 이 화면이 이어서 백엔드 콜백 API를 호출해요.
      path: '/auth/callback/:provider(google|kakao|naver)',
      name: 'auth-callback',
      component: () => import('@/views/OAuthCallbackView.vue'),
    },
    // 가입 1단계: 약관 동의 (콜백에서 미가입이면 이동)
    {
      path: '/signup/terms',
      name: 'signup-terms',
      component: () => import('@/views/SignupTermsView.vue'),
    },
    {
      path: '/account/terms',
      name: 'account-terms',
      component: () => import('@/views/SignupTermsView.vue'),
      props: { renewal: true },
    },
    // 가입 2단계: 무호 정하기
    {
      path: '/signup/profile',
      name: 'signup-profile',
      component: () => import('@/views/SignupProfileView.vue'),
    },
    // 가입 3단계: 문파 정하기 후 계정 생성
    {
      path: '/signup/sect',
      name: 'signup-sect',
      component: () => import('@/views/SignupSectView.vue'),
    },
    // 탈퇴 신청 후 30일 이내 다시 로그인했을 때: 복구 또는 새로 시작
    {
      path: '/account/recovery',
      name: 'account-recovery',
      component: () => import('@/views/AccountRecoveryView.vue'),
    },
    // 이용약관·개인정보 처리방침 공개 페이지 (로그인 불필요)
    {
      path: '/policies/:doc(terms|privacy)',
      name: 'policy',
      component: () => import('@/views/PolicyView.vue'),
    },
    // 화산문파 수련장 (연무장, 두루마리 기능, 폐관 수련·운기 조식)
    {
      path: '/',
      name: 'yard',
      component: () => import('@/views/YardView.vue'),
      meta: { requiresAuth: true },
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

// requiresAuth가 설정된 화면에 들어가기 전에 /me로 세션을 확인해요.
router.beforeEach(async (to) => {
  if (to.name === 'yard' && typeof to.query.invite === 'string') {
    sessionStorage.setItem('room-invite', to.query.invite.slice(0, 64))
    const query = { ...to.query }
    delete query.invite
    return { name: 'yard', query, replace: true }
  }
  if (!to.meta.requiresAuth) return

  try {
    await useAuthStore().refresh()
  } catch (error) {
    if (error.response?.data?.error?.code === 'RECONSENT_REQUIRED') return { name: 'account-terms' }
    // 401은 로그인이 필요한 경우로 처리하고, 그 외 오류는 세션 확인 실패로 안내해요.
    const reason = error.response?.status === 401 ? 'login-required' : 'session-check-failed'
    return { name: 'login', query: { reason } }
  }
})

export default router
