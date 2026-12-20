import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { askSobaek } from '@/api/sobaek'
import SpiritPet from '../SpiritPet.vue'

const { openPanel } = vi.hoisted(() => ({ openPanel: vi.fn() }))

vi.mock('@/api/sobaek', () => ({ askSobaek: vi.fn() }))
vi.mock('@/stores/rooms', () => ({ useRoomsStore: () => ({ joinedRoom: null }) }))
vi.mock('@/stores/yard', () => ({
  PANEL_TITLES: { taxonomy: '과목 관리' },
  useYardStore: () => ({ panel: { open: false, name: 'taxonomy' }, openPanel }),
}))

async function ask(wrapper, question) {
  await wrapper.get('input').setValue(question)
  await wrapper.get('form').trigger('submit')
  await flushPromises()
}

describe('소백 API 연결', () => {
  beforeEach(() => vi.resetAllMocks())

  it('사용자가 버튼을 눌렀을 때 확인된 시험 탭을 연다', async () => {
    askSobaek.mockResolvedValue({
      type: 'guide',
      text: '시험 탭에서 등록하세요.',
      navigation: { panel: 'taxonomy', tab: 'exams' },
    })
    const wrapper = mount(SpiritPet)
    await wrapper.get('[data-spirit-pet]').trigger('click')
    await ask(wrapper, '시험 추가 어디서 해?')
    expect(openPanel).not.toHaveBeenCalled()
    expect(askSobaek.mock.calls[0][0]).toMatchObject({ previousPanel: 'taxonomy' })
    await wrapper.get('.pet-bubble-link').trigger('click')
    expect(openPanel).toHaveBeenCalledWith('taxonomy', { tab: 'exams' })
    wrapper.unmount()
  })

  it('확인 질문을 다음 요청에 넘기고 미확인 답변에는 버튼을 숨긴다', async () => {
    askSobaek.mockResolvedValueOnce({ type: 'clarify', text: '어떤 작업부터 할까요?' })
    askSobaek.mockResolvedValueOnce({
      type: 'unknown',
      text: '확인되지 않았어요.',
      navigation: { panel: 'taxonomy', tab: 'exams' },
    })
    const wrapper = mount(SpiritPet)
    await wrapper.get('[data-spirit-pet]').trigger('click')
    await ask(wrapper, '추가하고 내보내기')
    await ask(wrapper, '엑셀 내보내기부터')
    expect(askSobaek.mock.calls[1][0]).toMatchObject({ previousQuestion: '추가하고 내보내기' })
    expect(wrapper.find('.pet-bubble-link').exists()).toBe(false)
    expect(wrapper.text()).toContain('확인되지 않았어요.')
    wrapper.unmount()
  })
})
