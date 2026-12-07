import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import SignupTermsView from '../SignupTermsView.vue'
import SignupProfileView from '../SignupProfileView.vue'
import PolicyView from '../PolicyView.vue'
import { useSignupStore } from '@/stores/signup'

vi.mock('@/api/auth', () => ({
  agreeSignupTerms: vi.fn(),
  checkNickname: vi.fn(),
  signup: vi.fn(),
}))
vi.mock('@/api/terms', () => ({ getTerms: vi.fn(), getPrivacyPolicy: vi.fn() }))

const api = await import('@/api/auth')
const termsApi = await import('@/api/terms')

const TERMS = [
  {
    type: 'SERVICE',
    title: '서비스 이용약관',
    required: true,
    version: '2026-12-07',
    content: '# 제1조 (목적)\n이 약관은...',
  },
  {
    type: 'PRIVACY',
    title: '개인정보 수집·이용',
    required: true,
    version: '2026-12-07',
    summary: '탈퇴 30일 뒤 파기해요.',
    content: '# 1. 수집 항목\n- 무호',
  },
  {
    type: 'AGE_14',
    title: '만 14세 이상 확인',
    required: true,
    version: '2026-12-07',
    summary: '만 14세 미만은 가입할 수 없어요.',
    content: '본인은 만 14세 이상입니다.',
  },
  {
    type: 'MARKETING',
    title: '마케팅 정보 수신',
    required: false,
    version: '2026-12-07',
    summary: '설정에서 언제든 끌 수 있어요.',
    content: '이메일 안내',
  },
]

const serverError = (status, code) => ({
  response: { status, data: { success: false, data: null, error: { code, message: '서버 문구' } } },
})

function makeRouter() {
  const Stub = { template: '<main>stub</main>' }
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/login', name: 'login', component: Stub },
      { path: '/signup/terms', name: 'signup-terms', component: SignupTermsView },
      { path: '/signup/profile', name: 'signup-profile', component: SignupProfileView },
      { path: '/policies/:doc(terms|privacy)', name: 'policy', component: PolicyView },
      { path: '/', name: 'yard', component: Stub },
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

const box = (wrapper, type) => wrapper.find(`input[name="${type}"]`)
const submitButton = (wrapper) => wrapper.find('.terms-form .submit')

beforeEach(() => {
  setActivePinia(createPinia())
  vi.clearAllMocks()
  termsApi.getTerms.mockResolvedValue(TERMS)
  api.checkNickname.mockResolvedValue({ available: true })
})

describe('가입 1단계 약관 동의', () => {
  it('항목마다 필수·선택과 요약을 보여 주고, 필수를 모두 체크해야 다음으로 가요', async () => {
    const { wrapper, router } = await mountAt('/signup/terms', SignupTermsView)
    expect(wrapper.find('h1').text()).toBe('입문 서약')
    const labels = wrapper.findAll('.terms-items label').map((label) => label.text())
    expect(labels).toEqual([
      '필수 서비스 이용약관에 동의',
      '필수 개인정보 수집·이용에 동의',
      '필수 만 14세 이상이에요',
      '선택 마케팅 정보 수신에 동의',
    ])
    expect(wrapper.find('#terms-summary-PRIVACY').text()).toBe('탈퇴 30일 뒤 파기해요.')
    expect(submitButton(wrapper).attributes('disabled')).toBeDefined()

    await box(wrapper, 'SERVICE').setValue(true)
    await box(wrapper, 'PRIVACY').setValue(true)
    expect(submitButton(wrapper).attributes('disabled')).toBeDefined()
    await box(wrapper, 'AGE_14').setValue(true)
    expect(submitButton(wrapper).attributes('disabled')).toBeUndefined()

    // 선택 항목은 체크하지 않으면 거부(false)로 보냄
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(api.agreeSignupTerms).toHaveBeenCalledWith([
      { type: 'SERVICE', version: '2026-12-07', agreed: true },
      { type: 'PRIVACY', version: '2026-12-07', agreed: true },
      { type: 'AGE_14', version: '2026-12-07', agreed: true },
      { type: 'MARKETING', version: '2026-12-07', agreed: false },
    ])
    expect(router.currentRoute.value.name).toBe('signup-profile')
    wrapper.unmount()
  })

  it('모두 동의는 선택 항목까지 한 번에 체크하고 해제해요', async () => {
    const { wrapper } = await mountAt('/signup/terms', SignupTermsView)
    const all = wrapper.find('.terms-all input')
    await all.setValue(true)
    expect(TERMS.every(({ type }) => box(wrapper, type).element.checked)).toBe(true)

    // 하나라도 풀면 모두 동의도 풀림
    await box(wrapper, 'MARKETING').setValue(false)
    expect(all.element.checked).toBe(false)
    expect(submitButton(wrapper).attributes('disabled')).toBeUndefined()

    await all.setValue(true)
    await all.setValue(false)
    expect(TERMS.some(({ type }) => box(wrapper, type).element.checked)).toBe(false)
    wrapper.unmount()
  })

  it('보기를 누르면 본문 창을 열고, Esc로 닫으면 보기 버튼으로 초점이 돌아와요', async () => {
    const { wrapper } = await mountAt('/signup/terms', SignupTermsView)
    const view = wrapper.find('[aria-label="서비스 이용약관 보기"]')
    await view.trigger('click')

    const dialog = wrapper.find('[role="dialog"]')
    expect(dialog.find('h2').text()).toBe('서비스 이용약관')
    expect(dialog.text()).toContain('2026. 12. 7. 시행')
    expect(dialog.find('.terms-document h3').text()).toBe('제1조 (목적)')
    expect(document.activeElement).toBe(dialog.find('.terms-dialog-close').element)

    await dialog.trigger('keydown', { key: 'Escape' })
    await flushPromises()
    expect(wrapper.find('[role="dialog"]').exists()).toBe(false)
    expect(document.activeElement).toBe(view.element)
    wrapper.unmount()
  })

  it('그 사이 약관이 바뀌면 새로 불러오고 다시 동의하게 해요', async () => {
    api.agreeSignupTerms.mockRejectedValue(serverError(409, 'TERMS_VERSION_OUTDATED'))
    const { wrapper, router } = await mountAt('/signup/terms', SignupTermsView)
    await wrapper.find('.terms-all input').setValue(true)
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(termsApi.getTerms).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[role="alert"]').text()).toBe(
      '약관이 바뀌었어요. 바뀐 내용을 확인하고 다시 동의해 주세요.',
    )
    expect(box(wrapper, 'SERVICE').element.checked).toBe(false)
    expect(router.currentRoute.value.name).toBe('signup-terms')
    wrapper.unmount()
  })

  it('가입 대기 정보가 없으면 로그인부터 다시 하라고 알려요', async () => {
    api.agreeSignupTerms.mockRejectedValue(serverError(400, 'SIGNUP_SESSION_EXPIRED'))
    const { wrapper } = await mountAt('/signup/terms', SignupTermsView)
    await wrapper.find('.terms-all input').setValue(true)
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(wrapper.find('[role="alert"]').text()).toBe(
      '가입 시간이 만료됐어요. 로그인부터 다시 해 주세요.',
    )
    expect(wrapper.find('.gate-link').text()).toBe('로그인 화면으로')
    wrapper.unmount()
  })

  it('약관을 불러오지 못하면 다시 불러오기를 보여 줘요', async () => {
    termsApi.getTerms.mockRejectedValueOnce(new Error('Network Error'))
    const { wrapper } = await mountAt('/signup/terms', SignupTermsView)
    expect(wrapper.find('[role="alert"]').text()).toBe(
      '약관을 불러오지 못했어요. 다시 시도해 주세요.',
    )
    await wrapper.find('.terms-retry').trigger('click')
    await flushPromises()
    expect(wrapper.find('.terms-form').exists()).toBe(true)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    wrapper.unmount()
  })

  it('정문 아래에 이용약관과 개인정보 처리방침 링크를 새 탭으로 둬요', async () => {
    const { wrapper } = await mountAt('/signup/terms', SignupTermsView)
    const links = wrapper.findAll('.gate-policies a')
    expect(
      links.map((link) => [link.text(), link.attributes('href'), link.attributes('target')]),
    ).toEqual([
      ['이용약관', '/policies/terms', '_blank'],
      ['개인정보 처리방침', '/policies/privacy', '_blank'],
    ])
    wrapper.unmount()
  })
})

describe('가입 2단계 무호 정하기', () => {
  it('추천 무호를 채우고 길이를 확인한 뒤 가입해요', async () => {
    useSignupStore().suggestedNickname = '청연'
    api.signup.mockResolvedValue({ id: 3, nickname: '매화검수' })
    const { wrapper, router } = await mountAt('/signup/profile', SignupProfileView)
    const input = wrapper.find('#nickname')
    expect(input.element.value).toBe('청연')
    expect(document.activeElement).toBe(input.element)

    await input.setValue(' 매 ')
    await wrapper.find('form').trigger('submit')
    expect(wrapper.find('[role="alert"]').text()).toBe('무호를 2~12자로 입력해 주세요.')
    expect(api.signup).not.toHaveBeenCalled()

    await input.setValue(' 매화검수 ')
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(api.signup).toHaveBeenCalledWith('매화검수')
    expect(router.currentRoute.value.name).toBe('yard')
    expect(useSignupStore().suggestedNickname).toBe('')
    wrapper.unmount()
  })

  it('약관 동의가 없으면 1단계로 돌려보내고 사유를 알려요', async () => {
    api.signup.mockRejectedValue(serverError(400, 'TERMS_AGREEMENT_REQUIRED'))
    const { wrapper, router } = await mountAt('/signup/profile', SignupProfileView)
    await wrapper.find('#nickname').setValue('매화검수')
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(router.currentRoute.value).toMatchObject({
      name: 'signup-terms',
      query: { reason: 'terms-required' },
    })
    wrapper.unmount()

    const terms = await mountAt('/signup/terms?reason=terms-required', SignupTermsView)
    expect(terms.wrapper.find('[role="alert"]').text()).toBe('약관 동의부터 해 주세요.')
    terms.wrapper.unmount()
  })

  it('무호가 겹치면 그 자리에서 알려요', async () => {
    api.signup.mockRejectedValue(serverError(409, 'NICKNAME_TAKEN'))
    const { wrapper, router } = await mountAt('/signup/profile', SignupProfileView)
    await wrapper.find('#nickname').setValue('매화검수')
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(wrapper.find('[role="alert"]').text()).toBe(
      '이미 쓰고 있는 무호예요. 다른 무호를 골라 주세요.',
    )
    expect(wrapper.find('.nickname-check').text()).toBe('이미 쓰는 무호예요')
    expect(router.currentRoute.value.name).toBe('signup-profile')
    wrapper.unmount()
  })
})

describe('무호 입력 중 확인', () => {
  beforeEach(() => vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] }))
  afterEach(() => vi.useRealTimers())

  async function wait(ms) {
    vi.advanceTimersByTime(ms)
    await flushPromises()
  }

  it('입력을 멈추면 확인해서 쓸 수 있는지 알려 줘요', async () => {
    useSignupStore().suggestedNickname = '청연'
    const { wrapper } = await mountAt('/signup/profile', SignupProfileView)
    const status = () => wrapper.find('.nickname-check').text()
    expect(api.checkNickname).not.toHaveBeenCalled()

    await wait(400)
    expect(api.checkNickname).toHaveBeenCalledWith('청연')
    expect(status()).toBe('쓸 수 있어요')

    api.checkNickname.mockResolvedValueOnce({ available: false })
    await wrapper.find('#nickname').setValue(' 매화 ')
    expect(status()).toBe('')
    await wait(399)
    expect(api.checkNickname).toHaveBeenCalledTimes(1)
    await wait(1)
    expect(api.checkNickname).toHaveBeenLastCalledWith('매화')
    expect(status()).toBe('이미 쓰는 무호예요')
    wrapper.unmount()
  })

  it('길이가 맞지 않으면 서버에 묻지 않아요', async () => {
    const { wrapper } = await mountAt('/signup/profile', SignupProfileView)
    await wrapper.find('#nickname').setValue('청')
    await wait(400)
    await wrapper.find('#nickname').setValue('가'.repeat(13))
    await wait(400)
    expect(api.checkNickname).not.toHaveBeenCalled()
    expect(wrapper.find('.nickname-check').text()).toBe('')
    wrapper.unmount()
  })

  it('늦게 도착한 앞선 응답은 무시해요', async () => {
    let resolveFirst
    api.checkNickname
      .mockImplementationOnce(() => new Promise((resolve) => (resolveFirst = resolve)))
      .mockResolvedValueOnce({ available: true })
    const { wrapper } = await mountAt('/signup/profile', SignupProfileView)

    await wrapper.find('#nickname').setValue('청운')
    await wait(400)
    expect(wrapper.find('.nickname-check').text()).toBe('확인하는 중…')
    await wrapper.find('#nickname').setValue('청운검')
    await wait(400)
    expect(wrapper.find('.nickname-check').text()).toBe('쓸 수 있어요')

    resolveFirst({ available: false })
    await flushPromises()
    expect(wrapper.find('.nickname-check').text()).toBe('쓸 수 있어요')
    wrapper.unmount()
  })

  it('가입 대기 정보가 없으면 확인할 때 알려 줘요', async () => {
    api.checkNickname.mockRejectedValue(serverError(400, 'SIGNUP_SESSION_EXPIRED'))
    useSignupStore().suggestedNickname = '청연'
    const { wrapper } = await mountAt('/signup/profile', SignupProfileView)
    await wait(400)
    expect(wrapper.find('[role="alert"]').text()).toBe(
      '가입 시간이 만료됐어요. 로그인부터 다시 해 주세요.',
    )
    expect(wrapper.find('.nickname-check').text()).toBe('')
    wrapper.unmount()
  })
})

describe('정책 공개 페이지', () => {
  it('경로에 따라 이용약관과 개인정보 처리방침을 보여 줘요', async () => {
    termsApi.getPrivacyPolicy.mockResolvedValue({
      title: '개인정보 처리방침',
      version: '2026-12-07',
      content: '# 1. 개인정보의 처리 목적\n- 회원 관리',
    })
    const { wrapper, router } = await mountAt('/policies/terms', PolicyView)
    expect(wrapper.find('h1').text()).toBe('서비스 이용약관')
    expect(wrapper.find('.terms-document h2').text()).toBe('제1조 (목적)')

    await router.push('/policies/privacy')
    await flushPromises()
    expect(wrapper.find('h1').text()).toBe('개인정보 처리방침')
    expect(wrapper.find('.policy-date').text()).toBe('2026. 12. 7. 시행')
    expect(wrapper.find('.terms-document li').text()).toBe('회원 관리')
    wrapper.unmount()
  })
})
