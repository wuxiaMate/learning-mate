import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import LoginView from '../LoginView.vue'
import OAuthCallbackView from '../OAuthCallbackView.vue'
import { useSignupStore } from '@/stores/signup'

vi.mock('@/api/auth', async (importOriginal) => {
  const actual = await importOriginal()
  return {
    ...actual,
    getAuthorizeUrl: vi.fn(),
    completeOAuth: vi.fn(),
    signup: vi.fn(),
    getMe: vi.fn(),
    logout: vi.fn(),
    devLogin: vi.fn(),
  }
})
vi.mock('@/lib/navigation', () => ({ redirectTo: vi.fn() }))

const api = await import('@/api/auth')
const { redirectTo } = await import('@/lib/navigation')

function makeRouter() {
  const Yard = { template: '<main>yard</main>' }
  const Stub = { template: '<main>stub</main>' }
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/login', name: 'login', component: LoginView },
      {
        path: '/auth/callback/:provider(google|kakao|naver)',
        name: 'auth-callback',
        component: OAuthCallbackView,
      },
      { path: '/signup/terms', name: 'signup-terms', component: Stub },
      { path: '/account/recovery', name: 'account-recovery', component: Stub },
      { path: '/policies/:doc(terms|privacy)', name: 'policy', component: Stub },
      { path: '/', name: 'yard', component: Yard },
    ],
  })
}

async function mountAt(path, component) {
  const router = makeRouter()
  router.push(path)
  await router.isReady()
  const wrapper = mount(component, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
  return { wrapper, router }
}

beforeEach(() => {
  setActivePinia(createPinia())
  localStorage.clear()
  vi.clearAllMocks()
})

afterEach(() => {
  vi.unstubAllEnvs()
})

describe('화산 정문 (로그인)', () => {
  it('제공자 버튼을 누르면 백엔드에서 받은 인가 주소로 이동해요', async () => {
    api.getAuthorizeUrl.mockResolvedValue('https://accounts.google.com/o/oauth2/v2/auth?x=1')
    const { wrapper } = await mountAt('/login', LoginView)
    const buttons = wrapper.findAll('.providers button')
    expect(buttons.map((button) => button.find(':scope > span:last-child').text())).toEqual([
      'Google로 계속하기',
      '카카오로 계속하기',
      '네이버로 계속하기',
    ])
    await buttons[0].trigger('click')
    expect(wrapper.text()).toContain('이동하는 중…')
    expect(buttons.every((button) => button.attributes('disabled') !== undefined)).toBe(true)
    await flushPromises()
    expect(api.getAuthorizeUrl).toHaveBeenCalledWith('google')
    expect(redirectTo).toHaveBeenCalledWith('https://accounts.google.com/o/oauth2/v2/auth?x=1')
    expect(localStorage.getItem('lm:lastProvider')).toBe('google')
    wrapper.unmount()
  })

  it('마지막으로 쓴 제공자 버튼에만 최근 사용을 붙이고 초점을 둬요', async () => {
    let mounted = await mountAt('/login', LoginView)
    expect(mounted.wrapper.find('.recent-badge').exists()).toBe(false)
    mounted.wrapper.unmount()

    localStorage.setItem('lm:lastProvider', 'kakao')
    mounted = await mountAt('/login', LoginView)
    const badges = mounted.wrapper.findAll('.recent-badge')
    expect(badges).toHaveLength(1)
    expect(badges[0].text()).toBe('최근 사용')
    const kakao = mounted.wrapper.find('[data-provider="kakao"]')
    expect(kakao.find('.recent-badge').exists()).toBe(true)
    expect(document.activeElement).toBe(kakao.element)
    mounted.wrapper.unmount()

    localStorage.setItem('lm:lastProvider', 'instagram')
    mounted = await mountAt('/login', LoginView)
    expect(mounted.wrapper.find('.recent-badge').exists()).toBe(false)
    mounted.wrapper.unmount()
  })

  it('인가 주소를 받지 못하면 안내하고 버튼을 다시 열어요', async () => {
    api.getAuthorizeUrl.mockRejectedValue({
      response: { data: { error: { code: 'UNSUPPORTED_PROVIDER', message: '서버 문구' } } },
    })
    const { wrapper } = await mountAt('/login', LoginView)
    await wrapper.find('[data-provider="naver"]').trigger('click')
    await flushPromises()
    const alert = wrapper.find('[role="alert"]')
    expect(alert.text()).toBe('지원하지 않는 로그인 제공자예요.')
    expect(wrapper.find('[data-provider="naver"]').attributes('disabled')).toBeUndefined()
    expect(redirectTo).not.toHaveBeenCalled()
    wrapper.unmount()
  })

  it('돌아온 사유를 안내해요', async () => {
    const cases = [
      ['login-required', '로그인이 필요해요.'],
      ['oauth-cancelled', '소셜 로그인을 취소했어요.'],
      ['session-check-failed', '로그인 상태를 확인하지 못했어요. 다시 시도해 주세요.'],
    ]
    for (const [reason, message] of cases) {
      const { wrapper } = await mountAt('/login?reason=' + reason, LoginView)
      expect(wrapper.find('.feedback').text()).toBe(message)
      wrapper.unmount()
    }
    const { wrapper } = await mountAt('/login?reason=logged-out', LoginView)
    expect(wrapper.find('.feedback').text()).toBe('로그아웃했어요.')
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    wrapper.unmount()
  })
})

describe('개발용 계정 입장 (npm run dev 전용)', () => {
  // 개발용 버튼은 비동기 컴포넌트라 불러올 때까지 기다려요.
  async function mountLogin() {
    const mounted = await mountAt('/login', LoginView)
    await vi.dynamicImportSettled()
    await flushPromises()
    return mounted
  }

  it('배포 환경에서는 개발용 버튼을 붙이지 않아요', async () => {
    vi.stubEnv('DEV', false)
    vi.stubEnv('VITE_DEV_ADMIN_NICKNAME', 'admin')
    const { wrapper } = await mountLogin()
    expect(wrapper.find('.dev-login').exists()).toBe(false)
    wrapper.unmount()
  })

  it.each(['테스트 계정 A', '테스트 계정 B'])(
    'admin 설정 없이 %s 버튼으로 입장해요',
    async (nickname) => {
      vi.stubEnv('VITE_DEV_ADMIN_NICKNAME', '')
      api.devLogin.mockResolvedValue({ nickname })
      const { wrapper, router } = await mountLogin()
      const buttons = wrapper.findAll('.dev-login button')
      expect(buttons.map((button) => button.text())).toEqual([
        '테스트 계정 A로 입장',
        '테스트 계정 B로 입장',
      ])

      await buttons.find((button) => button.text() === `${nickname}로 입장`).trigger('click')
      await flushPromises()
      expect(api.devLogin).toHaveBeenCalledExactlyOnceWith(nickname)
      expect(router.currentRoute.value.name).toBe('yard')
      wrapper.unmount()
    },
  )

  it('admin 설정에 테스트 계정 무호가 적혀 있어도 버튼을 중복해서 붙이지 않아요', async () => {
    vi.stubEnv('VITE_DEV_ADMIN_NICKNAME', '테스트 계정 A')
    const { wrapper } = await mountLogin()
    expect(wrapper.findAll('.dev-login button')).toHaveLength(2)
    wrapper.unmount()
  })

  it('admin 계정 무호가 있으면 버튼으로 테스트 로그인하고 연무장에 들어가요', async () => {
    vi.stubEnv('VITE_DEV_ADMIN_NICKNAME', 'admin')
    api.devLogin.mockResolvedValue({
      id: '01a23f7c-0000-7000-8000-000000000001',
      nickname: 'admin',
    })
    const { wrapper, router } = await mountLogin()
    const buttons = wrapper.findAll('.dev-login button')
    const [button] = buttons
    expect(buttons).toHaveLength(3)
    expect(button.text()).toBe('admin 계정으로 입장')
    // 정문에 들어오면 초점은 여전히 첫 소셜 로그인 버튼에 있어요.
    expect(document.activeElement).toBe(wrapper.find('[data-provider="google"]').element)

    await button.trigger('click')
    await flushPromises()
    expect(api.devLogin).toHaveBeenCalledWith('admin')
    expect(router.currentRoute.value.name).toBe('yard')
    wrapper.unmount()
  })

  it('테스트 로그인이 실패하면 이유를 보여 주고 버튼을 다시 열어요', async () => {
    vi.stubEnv('VITE_DEV_ADMIN_NICKNAME', 'admin')
    api.devLogin.mockRejectedValue(new Error('Network Error'))
    const { wrapper, router } = await mountLogin()
    await wrapper.find('.dev-login button').trigger('click')
    await flushPromises()
    expect(wrapper.find('.dev-login [role="alert"]').text()).toBe(
      'admin 계정으로 들어가지 못했어요. local 백엔드가 켜져 있는지 확인해 주세요.',
    )
    expect(wrapper.find('.dev-login button').attributes('disabled')).toBeUndefined()
    expect(router.currentRoute.value.name).toBe('login')
    wrapper.unmount()
  })
})

describe('소셜 로그인 콜백', () => {
  it('가입된 계정이면 쿼리를 지우고 연무장으로 들어가요', async () => {
    api.completeOAuth.mockResolvedValue({ status: 'LOGGED_IN', user: { id: 1, nickname: '청연' } })
    const { wrapper, router } = await mountAt(
      '/auth/callback/kakao?code=c0de&state=st4te',
      OAuthCallbackView,
    )
    expect(api.completeOAuth).toHaveBeenCalledWith('kakao', 'c0de', 'st4te')
    expect(router.currentRoute.value.name).toBe('yard')
    wrapper.unmount()
  })

  it('처음이면 추천 무호를 보관하고 약관 동의로 넘어가요', async () => {
    api.completeOAuth.mockResolvedValue({ status: 'SIGNUP_REQUIRED', suggestedNickname: '청연' })
    const { wrapper, router } = await mountAt(
      '/auth/callback/google?code=a&state=b',
      OAuthCallbackView,
    )
    expect(router.currentRoute.value.name).toBe('signup-terms')
    expect(useSignupStore().suggestedNickname).toBe('청연')
    expect(api.signup).not.toHaveBeenCalled()
    wrapper.unmount()
  })

  it('탈퇴 신청 후 30일 이내 계정이면 복구 화면으로 보내요', async () => {
    api.completeOAuth.mockResolvedValue({ status: 'RECOVERY_AVAILABLE' })
    const { wrapper, router } = await mountAt(
      '/auth/callback/kakao?code=a&state=b',
      OAuthCallbackView,
    )
    expect(router.currentRoute.value.name).toBe('account-recovery')
    wrapper.unmount()
  })

  it('제공자가 취소를 돌려주면 사유를 담아 정문으로 돌아가요', async () => {
    const { wrapper, router } = await mountAt(
      '/auth/callback/naver?error=access_denied',
      OAuthCallbackView,
    )
    expect(router.currentRoute.value).toMatchObject({
      name: 'login',
      query: { reason: 'oauth-cancelled' },
    })
    expect(api.completeOAuth).not.toHaveBeenCalled()
    wrapper.unmount()
  })

  it('code나 state가 없거나 콜백이 실패하면 처음부터 다시 하도록 안내해요', async () => {
    let mounted = await mountAt('/auth/callback/google?code=a', OAuthCallbackView)
    expect(mounted.wrapper.find('[role="alert"]').text()).toBe(
      '로그인을 처음부터 다시 시도해 주세요.',
    )
    expect(mounted.wrapper.find('.gate-link').text()).toBe('로그인 화면으로')
    mounted.wrapper.unmount()

    api.completeOAuth.mockRejectedValue({
      response: { data: { error: { code: 'OAUTH_FAILED', message: '서버 문구' } } },
    })
    mounted = await mountAt('/auth/callback/google?code=a&state=b', OAuthCallbackView)
    expect(mounted.wrapper.find('[role="alert"]').text()).toBe(
      '소셜 로그인에 실패했어요. 처음부터 다시 시도해 주세요.',
    )
    mounted.wrapper.unmount()
  })
})

describe('로그인 확인 가드', () => {
  it('세션이 없으면 사유와 함께 정문으로 보내요', async () => {
    const { default: router } = await import('@/router')
    api.getMe.mockRejectedValueOnce({ response: { status: 401 } })
    await router.push('/')
    expect(router.currentRoute.value).toMatchObject({
      name: 'login',
      query: { reason: 'login-required' },
    })

    api.getMe.mockRejectedValueOnce(new Error('network'))
    await router.push('/')
    expect(router.currentRoute.value.query.reason).toBe('session-check-failed')

    api.getMe.mockResolvedValueOnce({ id: 1, nickname: '청연' })
    await router.push('/')
    expect(router.currentRoute.value.name).toBe('yard')
  })
})
