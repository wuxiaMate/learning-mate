import { createRouter, createWebHistory } from 'vue-router'
import AppLayout from '@/layouts/AppLayout.vue'
import { useAuthStore } from '@/stores/auth'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    // PC01 강호 입문 (소셜 로그인) — 사이드바 없음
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
    // 사이드바가 있는 화면들
    {
      path: '/',
      component: AppLayout,
      children: [
        // 첫 화면은 로그인(PC01)
        { path: '', redirect: { name: 'login' } },
        // PC05 폐관 준비
        {
          path: 'focus/new',
          name: 'focus-new',
          component: () => import('@/views/FocusSetupView.vue'),
          meta: { requiresAuth: true },
        },
      ],
    },
    // PC06 폐관 수련 (몰입 화면) — 사이드바 없이 전체 화면
    {
      path: '/focus/:sessionId',
      name: 'focus-session',
      component: () => import('@/views/FocusSessionView.vue'),
      meta: { requiresAuth: true },
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

// requiresAuth가 설정된 화면에 들어가기 전에 /me로 세션을 확인해요.
router.beforeEach(async (to) => {
  if (!to.meta.requiresAuth) return

  try {
    await useAuthStore().refresh()
  } catch (error) {
    // 401은 로그인이 필요한 경우로 처리하고, 그 외 오류는 세션 확인 실패로 안내해요.
    const reason = error.response?.status === 401 ? 'login-required' : 'session-check-failed'
    return { name: 'login', query: { reason } }
  }
})

export default router
